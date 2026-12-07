package org.jboss.errai.bus.server.securityupdates;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.http.client.utils.URIBuilder;
import org.junit.Test;
import org.lesscss.LessCompiler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpRequestDecoder;

/** Runtime smoke coverage for the dependency APIs used by the older Errai stack. */
public class DependencyCompatibilityTest {
    @Test
    public void jacksonAndGsonCanExchangeJson() throws Exception {
        Map<String, String> original = Collections.singletonMap("text", "quotes: \" and <tags>");
        ObjectMapper mapper = new ObjectMapper();
        Gson gson = new Gson();
        assertEquals(original, gson.fromJson(mapper.writeValueAsString(original), Map.class));
        assertEquals(original, mapper.readValue(gson.toJson(original), Map.class));
    }

    @Test
    public void nettyHttpDecoderRemainsUsable() {
        EmbeddedChannel channel = new EmbeddedChannel(new HttpRequestDecoder());
        try {
            assertTrue(channel.writeInbound(Unpooled.copiedBuffer(
                    "GET /rpc HTTP/1.1\r\nHost: localhost\r\n\r\n", StandardCharsets.US_ASCII)));
            HttpRequest request = channel.readInbound();
            assertEquals("GET", request.method().name());
            assertEquals("/rpc", request.uri());
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    public void oldLessCompilerWorksWithUpdatedRhino() throws Exception {
        LessCompiler compiler = new LessCompiler();
        String css = compiler.compile("@tone: #123456; .example { color: @tone; }");
        assertTrue(css, css.contains("#123456"));
        assertTrue(css, css.contains(".example"));
    }

    @Test
    public void commonsUtilitiesRemainCompatible() throws Exception {
        String original = "<text> & \"quoted\"";
        assertEquals(original, StringEscapeUtils.unescapeHtml4(StringEscapeUtils.escapeHtml4(original)));
        assertEquals("a b", StringUtils.normalizeSpace("  a   b  "));
        assertEquals(original, IOUtils.toString(new ByteArrayInputStream(
                original.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8));
    }

    @Test
    public void httpClientUriBuilderStillEscapesParameters() throws Exception {
        String uri = new URIBuilder("https://example.invalid/search")
                .addParameter("q", "a&b c").build().toASCIIString();
        assertEquals("https://example.invalid/search?q=a%26b+c", uri);
    }
}
