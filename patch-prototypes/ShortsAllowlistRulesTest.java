package pl.ttc.mytube;

import java.nio.charset.StandardCharsets;
import java.util.Set;

public final class ShortsAllowlistRulesTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        Set<String> rules = ShortsAllowlist.parse("https://www.youtube.com/@PanDoktor\n" +
                "https://youtube.com/channel/UC1234567890123456789012\n" +
                "https://example.com/@Impostor\n@pan");
        check(rules.contains("@pandoktor") && rules.contains("UC1234567890123456789012"));
        check(!rules.contains("@impostor"));
        check(ShortsAllowlist.matches(bytes("/youtube.com/@PanDoktor/shorts"), rules));
        check(ShortsAllowlist.matches(bytes("channel=UC1234567890123456789012"), rules));
        check(!ShortsAllowlist.matches(bytes("/@pandoktorcopy"), rules));
        check(!ShortsAllowlist.matches(bytes("/UC1234567890123456789012extra"), rules));
        check(!ShortsAllowlist.matches(bytes("channel=UC1234567890123456789013"), rules));
        check(!ShortsAllowlist.matches(bytes("/@other"), rules));
        System.out.println("Shorts allowlist rules: OK");
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
