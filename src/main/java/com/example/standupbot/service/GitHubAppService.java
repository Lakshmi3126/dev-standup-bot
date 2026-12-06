
package com.example.standupbot.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.http.MediaType;

@Service
public class GitHubAppService {

    private final String appId;
    private final String privateKeyPath;
    private final ObjectMapper objectMapper;

    public GitHubAppService(
            @Value("${github.app.id}") String appId,
            @Value("${github.app.private-key-path}") String privateKeyPath,
            ObjectMapper objectMapper) {

        this.appId = appId;
        this.privateKeyPath = privateKeyPath;
        this.objectMapper = objectMapper;
    }

    public String generateAppJwt() {

        try {
            // 1. Load the GitHub App private key.
            PrivateKey privateKey = loadPrivateKey();

            // 2. Prepare JWT header.
            Map<String, Object> header = Map.of(
                    "alg", "RS256",
                    "typ", "JWT"
            );

            // 3. Prepare JWT claims.
            Instant now = Instant.now();

            Map<String, Object> claims = Map.of(
                    "iat", now.minusSeconds(60).getEpochSecond(),
                    "exp", now.plusSeconds(9 * 60).getEpochSecond(),
                    "iss", appId
            );

            // 4. Encode header and claims.
            String encodedHeader = encodeJson(header);
            String encodedClaims = encodeJson(claims);

            String unsignedToken = encodedHeader + "." + encodedClaims;

            // 5. Sign the token using RSA SHA-256.
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(unsignedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            String encodedSignature = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(signature.sign());

            // 6. Return the complete JWT.
            return unsignedToken + "." + encodedSignature;

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Failed to generate GitHub App JWT", e
            );
        }
    }

    private String encodeJson(Map<String, Object> data)
            throws JsonProcessingException {

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(objectMapper.writeValueAsBytes(data));
    }

    private PrivateKey loadPrivateKey()
            throws IOException, GeneralSecurityException {

        String pem = Files.readString(Path.of(privateKeyPath));

        boolean isPkcs1 = pem.contains("BEGIN RSA PRIVATE KEY");

        String base64 = pem
                .replaceAll("-----BEGIN [A-Z0-9 ]+-----", "")
                .replaceAll("-----END [A-Z0-9 ]+-----", "")
                .replaceAll("\\s", "");

        byte[] keyBytes = Base64.getDecoder().decode(base64);

        // GitHub may provide a PKCS#1 RSA key.
        // Java's RSA KeyFactory expects PKCS#8.
        if (isPkcs1) {
            keyBytes = wrapPkcs1InPkcs8(keyBytes);
        }

        PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(keyBytes);

        return KeyFactory.getInstance("RSA")
                .generatePrivate(keySpec);
    }

    private byte[] wrapPkcs1InPkcs8(byte[] pkcs1Key) throws IOException {

        // RSA encryption algorithm identifier:
        // OID 1.2.840.113549.1.1.1 followed by NULL.
        byte[] algorithmIdentifier = new byte[] {
                0x30, 0x0D,
                0x06, 0x09,
                0x2A, (byte) 0x86, 0x48, (byte) 0x86,
                (byte) 0xF7, 0x0D, 0x01, 0x01, 0x01,
                0x05, 0x00
        };

        byte[] version = new byte[] {
                0x02, 0x01, 0x00
        };

        byte[] privateKeyOctetString = derValue((byte) 0x04, pkcs1Key);

        byte[] contents = concatenate(
                version,
                algorithmIdentifier,
                privateKeyOctetString
        );

        return derValue((byte) 0x30, contents);
    }

    private byte[] derValue(byte tag, byte[] value) throws IOException {

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        output.write(tag);
        output.write(derLength(value.length));
        output.write(value);

        return output.toByteArray();
    }

    private byte[] derLength(int length) {

        if (length < 128) {
            return new byte[] { (byte) length };
        }

        int bytesNeeded = 0;
        int remaining = length;

        while (remaining > 0) {
            bytesNeeded++;
            remaining >>= 8;
        }

        byte[] result = new byte[bytesNeeded + 1];
        result[0] = (byte) (0x80 | bytesNeeded);

        for (int i = bytesNeeded; i > 0; i--) {
            result[i] = (byte) (length & 0xFF);
            length >>= 8;
        }

        return result;
    }

    private byte[] concatenate(byte[]... arrays) throws IOException {

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        for (byte[] array : arrays) {
            output.write(array);
        }

        return output.toByteArray();
    }

    public void testJwtGeneration() {
        String jwt = generateAppJwt();

        System.out.println("JWT generated successfully!");
        System.out.println("JWT length: " + jwt.length());
    }
    public String generateInstallationToken(Long installationId) {

    if (installationId == null || installationId <= 0) {
        throw new IllegalArgumentException("Invalid GitHub installation ID");
    }

    String jwt = generateAppJwt();

    InstallationTokenResponse response = RestClient.create()
            .post()
            .uri("https://api.github.com/app/installations/{id}/access_tokens",
                    installationId)
            .contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer " + jwt)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .retrieve()
            .body(InstallationTokenResponse.class);

    if (response == null || response.token() == null
            || response.token().isBlank()) {
        throw new IllegalStateException(
                "GitHub did not return an installation access token"
        );
    }

    return response.token();
}

private record InstallationTokenResponse(
        String token,
        String expires_at
) {}
}