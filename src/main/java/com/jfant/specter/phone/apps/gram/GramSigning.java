package com.jfant.specter.phone.apps.gram;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * The DonutGram request signature (X-Gram-Sig): HMAC-SHA256 with the release-build key over the method, path with
 * query, unix time, body hash, Authorization header hash, capture ticket and caption header, one per line. Must match
 * {@code signedText} in the server's src/gramcamera.js exactly (GramSigningTest checks a vector the server made).
 */
final class GramSigning {
   private GramSigning() {
   }

   static String text(String method, String pathAndQuery, long ts, byte[] body, String authorization, String capture, String caption) {
      return String.join("\n", "donutgram-v1", method, pathAndQuery, Long.toString(ts), sha256(body),
         sha256(authorization.getBytes(StandardCharsets.UTF_8)), capture, caption);
   }

   static String sign(byte[] key, String text) {
      try {
         Mac mac = Mac.getInstance("HmacSHA256");
         mac.init(new SecretKeySpec(key, "HmacSHA256"));
         return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
      } catch (GeneralSecurityException e) {
         throw new IllegalStateException(e);
      }
   }

   static String sha256(byte[] data) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }
}
