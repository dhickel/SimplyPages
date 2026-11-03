package io.mindspice.demo.integration;

import io.mindspice.demo.DemoApplication;
import io.mindspice.demo.DemoController;
import io.mindspice.demo.SandboxSecurityFilter;
import io.mindspice.demo.pages.ChartExamples;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.Collections;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = DemoApplication.class)
@AutoConfigureMockMvc
class ChartIntegrationTest {
    @Autowired MockMvc mvc;

    @Test void chartFeatureSupportsFullDocumentHxAndNativeGetRepresentations() throws Exception {
        var full = mvc.perform(get("/demos/features/charts").param("dataset", "baseline"))
            .andExpect(status().isOk()).andReturn();
        var fullDoc = Jsoup.parse(full.getResponse().getContentAsString());
        assertEquals(1, fullDoc.select("main").size());
        assertEquals(1, fullDoc.select("main h1").size());
        assertNotNull(fullDoc.getElementById("chart-refresh"));
        assertTrue(fullDoc.select("#chart-refresh svg").size() >= 1);
        assertTrue(fullDoc.select("#chart-refresh table").size() >= 1);
        assertEquals("HX-Request", full.getResponse().getHeader("Vary"));
        assertEquals("/demos/features/charts", fullDoc.selectFirst("#chart-refresh form").attr("action"));
        assertEquals("/demos/fragments/charts", fullDoc.selectFirst("#chart-refresh form").attr("hx-get"));

        var hx = mvc.perform(get("/demos/features/charts").param("dataset", "comparison")
                .header("HX-Request", "true"))
            .andExpect(status().isOk()).andReturn();
        String hxHtml = hx.getResponse().getContentAsString();
        assertFalse(hxHtml.startsWith("<!DOCTYPE html>"));
        assertFalse(hxHtml.contains("sp-site-demo-sidebar"));
        assertTrue(hxHtml.contains("id=\"chart-refresh\""));
        assertEquals("HX-Request", hx.getResponse().getHeader("Vary"));

        var nativeGet = mvc.perform(get("/demos/features/charts").param("dataset", "comparison"))
            .andExpect(status().isOk()).andReturn();
        assertEquals("comparison", Jsoup.parse(nativeGet.getResponse().getContentAsString())
            .selectFirst("#chart-refresh option[selected]").attr("value"));
    }

    @Test void chartFragmentIsOneStableStatelessOuterHtmlWrapper() throws Exception {
        MockHttpSession session = null;
        String token = null;
        String firstBaseline = null;
        for (String dataset : new String[]{"baseline", "comparison", "baseline"}) {
            var request = get("/demos/fragments/charts").param("dataset", dataset);
            if (session != null) request.session(session);
            var result = mvc.perform(request)
                .andExpect(status().isOk()).andReturn();
            var doc = Jsoup.parseBodyFragment(result.getResponse().getContentAsString());
            assertEquals(1, doc.select("#chart-refresh").size(), dataset);
            assertEquals(1, doc.select("#chart-refresh form").size(), dataset);
            assertTrue(doc.select("#chart-refresh svg").size() >= 1, dataset);
            assertTrue(doc.select("#chart-refresh table").size() >= 1, dataset);
            assertEquals(dataset, doc.selectFirst("#chart-refresh option[selected]").attr("value"));
            assertEquals("baseline".equals(dataset) ? "18.0" : "14.0",
                doc.selectFirst("#chart-refresh tbody td").text());
            // All /demos GETs initialize site security; charts must add no session-owned state.
            session = (MockHttpSession) result.getRequest().getSession(false);
            assertNotNull(session);
            assertEquals(java.util.List.of(SandboxSecurityFilter.TOKEN_ATTRIBUTE),
                Collections.list(session.getAttributeNames()));
            String currentToken = (String) session.getAttribute(SandboxSecurityFilter.TOKEN_ATTRIBUTE);
            if (token == null) token = currentToken;
            assertEquals(token, currentToken);
            String html = result.getResponse().getContentAsString();
            if ("baseline".equals(dataset)) {
                if (firstBaseline == null) firstBaseline = html;
                else assertEquals(firstBaseline, html);
            }
        }
    }

    @Test void chartHandlerRendersWithoutAnySessionDependency() {
        var controller = new DemoController(null, null);
        for (String dataset : new String[]{"baseline", "comparison", "baseline"}) {
            var response = new MockHttpServletResponse();
            assertEquals(ChartExamples.refresh(dataset), controller.charts(dataset, response));
            assertEquals(200, response.getStatus());
            assertTrue(response.getHeaderNames().isEmpty());
        }
    }

    @Test void chartDatasetAllowlistRejectsUnknownAndScriptValues() throws Exception {
        for (String dataset : new String[]{"unknown", "", "<script>alert(1)</script>"}) {
            var fragment = mvc.perform(get("/demos/fragments/charts").param("dataset", dataset))
                .andExpect(status().isBadRequest()).andReturn();
            var fragmentDoc = Jsoup.parseBodyFragment(fragment.getResponse().getContentAsString());
            assertTrue(fragmentDoc.select("script, svg, table").isEmpty());
            assertTrue(fragmentDoc.text().contains("Choose the baseline or comparison chart dataset."));
            for (String hx : new String[]{"true", "false"}) {
                var result = mvc.perform(get("/demos/features/charts").param("dataset", dataset).header("HX-Request", hx))
                    .andExpect(status().isBadRequest()).andReturn();
                var doc = Jsoup.parse(result.getResponse().getContentAsString());
                assertTrue(doc.select("svg, table").isEmpty());
                assertNull(doc.getElementById("chart-refresh"));
                assertTrue(doc.text().contains("Choose the baseline or comparison chart dataset."));
                assertEquals("HX-Request", result.getResponse().getHeader("Vary"));
                assertEquals("false".equals(hx), !doc.select("main").isEmpty());
            }
        }
        var defaultDataset = mvc.perform(get("/demos/fragments/charts"))
            .andExpect(status().isOk()).andReturn();
        assertEquals("baseline", Jsoup.parseBodyFragment(defaultDataset.getResponse().getContentAsString())
            .selectFirst("#chart-refresh option[selected]").attr("value"));
    }

    @Test void chartFeatureUsesExactHxSelectionAndPreservesExistingVaryTokens() throws Exception {
        for (String hx : new String[]{"TrUe", " true ", "false"}) {
            var result = mvc.perform(get("/demos/features/charts").header("HX-Request", hx))
                .andExpect(status().isOk()).andReturn();
            assertEquals(!"TrUe".equals(hx), !Jsoup.parse(result.getResponse().getContentAsString()).select("main").isEmpty());
            assertTrue(result.getResponse().getHeaders("Vary").contains("HX-Request"));
        }
        var request = new org.springframework.mock.web.MockHttpServletRequest("GET", "/demos/features/charts");
        request.addHeader("HX-Request", "true");
        for (String vary : new String[]{"Accept-Encoding", "Accept-Encoding, hx-request"}) {
            var response = new MockHttpServletResponse();
            response.addHeader("Vary", vary);
            new DemoController(null, null).example(request, response);
            assertEquals(vary.contains("hx-request") ? java.util.List.of(vary) : java.util.List.of(vary, "HX-Request"),
                java.util.List.copyOf(response.getHeaders("Vary")));
        }
    }

    @Test void apiEntryLinksToCoreAndChartsNativeJavadocs() throws Exception {
        var result = mvc.perform(get("/api")).andExpect(status().isOk()).andReturn();
        var doc = Jsoup.parse(result.getResponse().getContentAsString());
        for (String path : new String[]{"/javadocs/index.html", "/javadocs-charts/index.html",
            "/javadocs-charts/io/mindspice/simplypages/charts/package-summary.html"}) {
            assertNotNull(doc.selectFirst("a[href='" + path + "']"), path);
            mvc.perform(get(path)).andExpect(status().isOk());
        }
        for (String type : new String[]{"BarChart", "LineChart", "PieChart", "ScatterChart", "ChartOptions",
            "ChartSeries", "CategoricalData", "DataPoint", "ScatterSeries", "PieSlice"}) {
            var reference = mvc.perform(get("/javadocs-charts/io/mindspice/simplypages/charts/" + type + ".html"))
                .andExpect(status().isOk()).andReturn();
            assertTrue(Jsoup.parse(reference.getResponse().getContentAsString()).text().contains(type), type);
        }
    }
}
