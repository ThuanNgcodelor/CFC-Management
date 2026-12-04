package com.cfc.system.platform.officeview;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/** No-login "Mở văn bản" email link for non-confidential Office documents, same JWT approach as HrWordEditorTokens. */
@Component
@RequiredArgsConstructor
public class OfficeViewLinkTokens {

    private static final String CLAIM_DOCUMENT_ID = "docId";
    private static final String CLAIM_RECIPIENT_ID = "recipientId";

    private final OfficeViewLinkSettings settings;

    public String sign(String documentId, String recipientUserId) {
        settings.requireConfigured();
        long expiryMillis = settings.expiryDays() * 86_400_000L;
        return Jwts.builder()
                .claims(Map.of(CLAIM_DOCUMENT_ID, documentId, CLAIM_RECIPIENT_ID, recipientUserId))
                .expiration(new Date(System.currentTimeMillis() + expiryMillis))
                .signWith(Keys.hmacShaKeyFor(settings.secret().getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    public Claims verify(String token) {
        settings.requireConfigured();
        var jwt = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(settings.secret().getBytes(StandardCharsets.UTF_8)))
                .build().parseSignedClaims(token);
        if (!"HS256".equals(jwt.getHeader().getAlgorithm())) {
            throw new IllegalArgumentException("Invalid signing algorithm");
        }
        Map<String, Object> claims = jwt.getPayload();
        return new Claims((String) claims.get(CLAIM_DOCUMENT_ID), (String) claims.get(CLAIM_RECIPIENT_ID));
    }

    public record Claims(String documentId, String recipientUserId) {}
}
