package io.github.slashispy.quicktaskauth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.slashispy.quicktaskauth.api.JwksResource;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class JwksEncodingTest {

    @Test
    void stripsLeadingSignByteAndUsesUrlSafeNoPadding() {
        // 65537 = 0x010001 -> "AQAB" in base64url
        assertEquals("AQAB", JwksResource.b64url(BigInteger.valueOf(65537)));
        // 0x80 needs a sign byte in BigInteger.toByteArray(); it must be stripped
        assertEquals("gA", JwksResource.b64url(BigInteger.valueOf(0x80)));
    }
}
