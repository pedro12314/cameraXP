const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");

initializeApp();

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");
const GEMINI_MODEL = process.env.MODERATION_MODEL || "gemini-2.5-flash";

const MAX_BASE64_CHARS = 360000;
const ALLOWED_MIME_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);
const ALLOWED_CATEGORIES = new Set([
  "safe",
  "sexual",
  "nudity",
  "violence",
  "self_harm",
  "illegal",
  "hate",
  "csam",
  "safety_filter",
  "restricted",
]);

const MODERATION_PROMPT = `
You are a strict content safety moderator for a mobile camera and chat app.
Analyze the attached image carefully.

BLOCK the image (allowed = false) if it contains ANY of the following:
- nudity or pornographic / sexually explicit content (18+, NSFW, exposed genitals, sexual acts, explicit lingerie/erotic poses)
- child exploitation or sexualization of minors
- graphic violence, gore, severe injuries, blood, or corpses
- self-harm, suicide, or encouragement of self-harm
- illegal drugs, drug paraphernalia, illegal weapons, explosives, or clearly illegal acts
- hate symbols, extremist propaganda, or harassment imagery

ALLOW (allowed = true) normal everyday photos: faces, selfies, clothed people, landscapes, pets, food, objects, documents, art without nudity/gore.

Respond ONLY with valid JSON:
{"allowed": true, "category": "safe"}
or
{"allowed": false, "category": "sexual|nudity|violence|self_harm|illegal|hate|csam"}
`.trim();

// Soft per-instance rate limiter (6 requests / 30s per UID)
const RATE_WINDOW_MS = 30000;
const RATE_MAX_REQUESTS = 6;
const rateBuckets = new Map();

function isRateLimited(uid) {
  const now = Date.now();
  const cutoff = now - RATE_WINDOW_MS;
  const arr = (rateBuckets.get(uid) || []).filter((t) => t > cutoff);
  if (arr.length >= RATE_MAX_REQUESTS) {
    rateBuckets.set(uid, arr);
    return true;
  }
  arr.push(now);
  rateBuckets.set(uid, arr);
  return false;
}

function hasValidMagicBytes(buf, mimeType) {
  if (!buf || buf.length < 12) return false;
  if (mimeType === "image/jpeg") {
    return buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff;
  }
  if (mimeType === "image/png") {
    return buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47;
  }
  if (mimeType === "image/webp") {
    return (
      buf.toString("ascii", 0, 4) === "RIFF" &&
      buf.toString("ascii", 8, 12) === "WEBP"
    );
  }
  return false;
}

function parseVerdict(raw) {
  const promptBlock = raw?.promptFeedback?.blockReason;
  if (promptBlock && promptBlock !== "BLOCK_REASON_UNSPECIFIED") {
    return { verdict: "block", category: "safety_filter" };
  }

  const candidates = raw?.candidates;
  if (!Array.isArray(candidates) || candidates.length === 0) {
    return { verdict: "block", category: "safety_filter" };
  }

  const first = candidates[0];
  const finishReason = String(first?.finishReason || "").toUpperCase();
  if (
    ["SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION"].includes(
      finishReason
    )
  ) {
    return { verdict: "block", category: "safety_filter" };
  }

  const text = String(first?.content?.parts?.[0]?.text || "")
    .trim()
    .replace(/^```json\s*/i, "")
    .replace(/^```\s*/i, "")
    .replace(/\s*```$/i, "")
    .trim();

  if (!text) return null;

  const parsed = JSON.parse(text);
  const allowed = parsed?.allowed === true;
  if (allowed) {
    return { verdict: "allow" };
  }
  const rawCat = String(parsed?.category || "restricted").toLowerCase().trim();
  const category = ALLOWED_CATEGORIES.has(rawCat) ? rawCat : "restricted";
  return { verdict: "block", category };
}

exports.moderateImage = onRequest(
  {
    region: "europe-west1",
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 15,
    memory: "256MiB",
    cors: false,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      return res.status(405).json({ error: "method_not_allowed" });
    }

    const authHeader = String(req.headers.authorization || "");
    if (!authHeader.startsWith("Bearer ")) {
      return res.status(401).json({ error: "unauthorized" });
    }
    const idToken = authHeader.slice(7).trim();
    if (!idToken) {
      return res.status(401).json({ error: "unauthorized" });
    }

    let decoded;
    try {
      decoded = await getAuth().verifyIdToken(idToken);
    } catch {
      return res.status(401).json({ error: "unauthorized" });
    }

    if (isRateLimited(decoded.uid)) {
      return res.status(429).json({ error: "rate_limited" });
    }

    const body = req.body || {};
    const imageBase64 = String(body.imageBase64 || "").replace(/\s+/g, "");
    const mimeType = String(body.mimeType || "image/jpeg").toLowerCase().trim();

    if (!ALLOWED_MIME_TYPES.has(mimeType)) {
      return res.status(415).json({ error: "invalid_format" });
    }
    if (!imageBase64 || imageBase64.length > MAX_BASE64_CHARS) {
      return res.status(413).json({ error: "image_too_large" });
    }

    let imageBytes;
    try {
      imageBytes = Buffer.from(imageBase64, "base64");
    } catch {
      return res.status(400).json({ error: "invalid_format" });
    }
    if (!hasValidMagicBytes(imageBytes, mimeType)) {
      return res.status(400).json({ error: "invalid_format" });
    }

    const apiKey = GEMINI_API_KEY.value();
    if (!apiKey) {
      return res.status(503).json({ error: "moderation_not_configured" });
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 10000);

    try {
      const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
        GEMINI_MODEL
      )}:generateContent?key=${encodeURIComponent(apiKey)}`;

      const upstream = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        signal: controller.signal,
        body: JSON.stringify({
          contents: [
            {
              parts: [
                { text: MODERATION_PROMPT },
                { inlineData: { mimeType, data: imageBase64 } },
              ],
            },
          ],
          generationConfig: {
            responseMimeType: "application/json",
            temperature: 0,
          },
        }),
      });

      if (!upstream.ok) {
        return res.status(503).json({ error: "moderation_unavailable" });
      }

      const data = await upstream.json();
      const verdict = parseVerdict(data);
      if (!verdict) {
        return res.status(503).json({ error: "moderation_unavailable" });
      }
      return res.status(200).json(verdict);
    } catch {
      return res.status(503).json({ error: "moderation_unavailable" });
    } finally {
      clearTimeout(timer);
    }
  }
);
