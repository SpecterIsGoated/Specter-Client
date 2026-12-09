package com.jfant.specter.phone.apps.gram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The client's DonutGram signature must equal the server's (vectors made with server src/gramcamera.js). */
class GramSigningTest {
   private static final byte[] KEY = new byte[32];

   static {
      Arrays.fill(KEY, (byte)7);
   }

   @Test
   void uploadLikeCallMatchesServer() {
      String text = GramSigning.text("POST", "/v1/gram/posts?x=1", 1800000000L, "{\"like\":true}".getBytes(StandardCharsets.UTF_8),
         "Bearer abc.def", "0123456789abcdef01234567", "My%20base");
      assertEquals("972576b65a0c2994ebc132f98fc40bceef81b297adc8740992d2c50aec0de784", GramSigning.sign(KEY, text));
   }

   @Test
   void plainGetMatchesServer() {
      String text = GramSigning.text("GET", "/v1/gram/feed", 1800000000L, new byte[0], "", "", "");
      assertEquals("5572947a19b39638aa54b1e7cbea5ef8ca38ca400f4ae6bd6a00c5f8351684d5", GramSigning.sign(KEY, text));
   }
}
