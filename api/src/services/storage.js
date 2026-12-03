/**
 * Receipt storage. With the R2_* variables set, files go to Cloudflare R2 (private bucket);
 * otherwise they are kept in PostgreSQL, which is fine for testing and small volumes.
 */
import crypto from "node:crypto";
import { DeleteObjectCommand, GetObjectCommand, PutObjectCommand, S3Client } from "@aws-sdk/client-s3";
import { getSignedUrl } from "@aws-sdk/s3-request-presigner";
import { query } from "../db.js";

const endpoint = (process.env.R2_ENDPOINT || (process.env.R2_ACCOUNT_ID ? `https://${process.env.R2_ACCOUNT_ID}.r2.cloudflarestorage.com` : "")).replace(/\/$/, "");
const bucket = process.env.R2_BUCKET;
export const r2Enabled = Boolean(endpoint && bucket && process.env.R2_ACCESS_KEY_ID && process.env.R2_SECRET_ACCESS_KEY);

const s3 = r2Enabled
  ? new S3Client({
      region: "auto",
      endpoint,
      forcePathStyle: true,
      credentials: { accessKeyId: process.env.R2_ACCESS_KEY_ID, secretAccessKey: process.env.R2_SECRET_ACCESS_KEY },
      requestChecksumCalculation: "WHEN_REQUIRED",
      responseChecksumValidation: "WHEN_REQUIRED",
    })
  : null;

export async function saveFile(userId, buffer, mime) {
  const id = crypto.randomUUID();
  if (r2Enabled) {
    const key = `receipts/${userId}/${id}`;
    await s3.send(new PutObjectCommand({ Bucket: bucket, Key: key, Body: buffer, ContentType: mime }));
    await query("INSERT INTO files (id, user_id, mime, size, storage, r2_key) VALUES ($1,$2,$3,$4,'r2',$5)", [id, userId, mime, buffer.length, key]);
  } else {
    await query("INSERT INTO files (id, user_id, mime, size, storage, data) VALUES ($1,$2,$3,$4,'db',$5)", [id, userId, mime, buffer.length, buffer]);
  }
  return id;
}

/** Returns { redirect } for R2 (short-lived signed link) or { mime, data } for database storage. */
export async function readFile(userId, id) {
  const { rows } = await query("SELECT mime, storage, r2_key, data FROM files WHERE id = $1 AND user_id = $2", [id, userId]);
  if (!rows.length) return null;
  const f = rows[0];
  if (f.storage === "r2") return { redirect: await getSignedUrl(s3, new GetObjectCommand({ Bucket: bucket, Key: f.r2_key }), { expiresIn: 600 }) };
  return { mime: f.mime, data: f.data };
}

export async function deleteUserFiles(userId) {
  if (!r2Enabled) return;
  const { rows } = await query("SELECT r2_key FROM files WHERE user_id = $1 AND storage = 'r2'", [userId]);
  await Promise.allSettled(rows.map((r) => s3.send(new DeleteObjectCommand({ Bucket: bucket, Key: r.r2_key }))));
}
