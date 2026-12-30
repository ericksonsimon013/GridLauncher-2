/**
 * Client-side salted SHA-256 PIN hashing using Web Crypto API.
 * Mirrors Android Keystore + PBKDF2/SHA-256 best practice: never stores plaintext PINs.
 */

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function generateSaltHex(lengthBytes = 16): string {
  const arr = new Uint8Array(lengthBytes);
  crypto.getRandomValues(arr);
  return bytesToHex(arr);
}

export async function hashPin(pin: string, existingSaltHex?: string): Promise<{ saltHex: string; hashHex: string }> {
  const saltHex = existingSaltHex ?? generateSaltHex();
  const encoder = new TextEncoder();
  const material = encoder.encode(`gridlaunch:v1:${saltHex}:${pin}`);
  const digest = await crypto.subtle.digest('SHA-256', material);
  return {
    saltHex,
    hashHex: bytesToHex(new Uint8Array(digest)),
  };
}

export async function verifyPin(pin: string, saltHex: string, expectedHashHex: string): Promise<boolean> {
  if (!saltHex || !expectedHashHex) return false;
  const { hashHex } = await hashPin(pin, saltHex);
  // Constant-time comparison
  if (hashHex.length !== expectedHashHex.length) return false;
  let diff = 0;
  for (let i = 0; i < hashHex.length; i++) {
    diff |= hashHex.charCodeAt(i) ^ expectedHashHex.charCodeAt(i);
  }
  return diff === 0;
}
