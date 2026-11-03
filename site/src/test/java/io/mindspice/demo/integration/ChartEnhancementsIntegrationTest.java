package io.mindspice.demo.integration;

import io.mindspice.demo.DemoApplication;
import io.mindspice.demo.SandboxSecurityFilter;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = DemoApplication.class)
@AutoConfigureMockMvc
class ChartEnhancementsIntegrationTest {
    @Autowired MockMvc mvc;

    @Test void enhancementSectionsAreRealServerRenderedChartOutput() throws Exception {
        var result = mvc.perform(get("/demos/features/charts").param("dataset", "baseline"))
            .andExpect(status().isOk()).andReturn();
        Document doc = Jsoup.parse(result.getResponse().getContentAsString());

        for (String id : List.of("chart-data", "chart-families", "chart-colors", "chart-stacking", "chart-compact"))
            assertNotNull(doc.getElementById(id), id);
        assertEquals(4, doc.select("#chart-colors-preview > .sp-chart-demo-item").size());
        assertEquals(4, doc.select("#chart-colors-preview .sp-chart").size());
        assertEquals(2, doc.select("#chart-stacking-preview .sp-chart").size());
        assertEquals(2, doc.select("#chart-compact-preview .sp-chart").size());
        assertTrue(doc.select("#chart-colors-preview svg, #chart-stacking-preview svg, #chart-compact-preview svg").size() >= 8);
        assertTrue(doc.select("#chart-colors-preview script, #chart-colors-preview style")
            .isEmpty(), "chart previews must not inject scripts or style elements");
        assertTrue(doc.select("svg").stream().allMatch(svg -> "svg".equals(svg.tagName())
            && "http://www.w3.org/2000/svg".equals(svg.attr("xmlns"))));
    }

    @Test void colorIndicesAndStackedTablesMatchTheDisplayedSeries() throws Exception {
        Document doc = Jsoup.parse(mvc.perform(get("/demos/features/charts").param("dataset", "baseline"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        for (Element chart : doc.select("#chart-colors-preview .sp-chart")) {
            var marks = chart.select("svg [data-series-index]");
            var swatches = chart.select(".sp-chart-legend [data-series-index]");
            assertFalse(marks.isEmpty(), chart.className());
            assertFalse(swatches.isEmpty(), chart.className());
            assertEquals(marks.stream().map(mark -> mark.attr("data-series-index")).distinct().toList(),
                swatches.stream().map(mark -> mark.attr("data-series-index")).distinct().toList());
            assertTrue(marks.stream().allMatch(mark ->
                mark.attr("fill").contains("var(--sp-chart-color-")
                    || mark.attr("stroke").contains("var(--sp-chart-color-")));
        }

        String[][] expected = {{"10.0", "5.0", "-2.0"}, {"-6.0", "4.0", "3.0"},
            {"8.0", "-3.0", "5.0"}, {"-4.0", "2.0", "-1.0"}};
        for (String id : List.of("chart-stacking-grouped", "chart-stacking-stacked")) {
            var rows = doc.select("#" + id + " table tbody tr");
            assertEquals(4, rows.size(), id);
            for (int row = 0; row < expected.length; row++)
                assertArrayEquals(expected[row], rows.get(row).select("td").eachText().toArray(String[]::new), id + " row " + row);
            assertEquals(12, doc.select("#" + id + " svg rect[data-series-index]").size(), id);
        }
    }

    @Test void compactOptionsRemoveOnlyOptionalVisualsAndKeepCompleteTables() throws Exception {
        Document doc = Jsoup.parse(mvc.perform(get("/demos/features/charts").param("dataset", "baseline"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        Element dense = doc.getElementById("chart-compact-dense");
        assertNotNull(dense);
        assertEquals(128, dense.select("table tbody tr").size());
        assertTrue(dense.select(".sp-chart-legend").isEmpty());
        assertTrue(dense.select("svg line[stroke='#374151']").size() >= 2);
        assertTrue(dense.select("svg text").size() > 4);
        assertTrue(dense.select("svg line[stroke='#e5e7eb']").isEmpty());
        assertTrue(dense.select("svg circle").isEmpty());
        assertEquals(1, doc.select("#chart-compact-singleton svg circle").size());
    }

    @Test void existingRefreshKeepsTheCustomizedSlotChartAndDatasetValues() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = null;
        String firstBaseline = null;
        for (String dataset : List.of("baseline", "comparison", "baseline")) {
            var result = mvc.perform(get("/demos/fragments/charts").param("dataset", dataset).session(session))
                .andExpect(status().isOk()).andReturn();
            Document doc = Jsoup.parseBodyFragment(result.getResponse().getContentAsString());
            Element chart = doc.selectFirst("#chart-refresh .sp-chart");
            assertNotNull(chart);
            assertTrue(chart.select("svg [data-series-index]").stream().allMatch(mark ->
                mark.attr("fill").contains("var(--sp-chart-color-")
                    || mark.attr("stroke").contains("var(--sp-chart-color-")));
            assertEquals(dataset.equals("comparison") ? "14.0" : "18.0",
                doc.selectFirst("#chart-refresh table tbody td").text());
            assertEquals(dataset, doc.selectFirst("#chart-refresh option[selected]").attr("value"));
            assertSame(session, result.getRequest().getSession(false));
            assertEquals(List.of(SandboxSecurityFilter.TOKEN_ATTRIBUTE), Collections.list(session.getAttributeNames()));
            String currentToken = (String) session.getAttribute(SandboxSecurityFilter.TOKEN_ATTRIBUTE);
            assertNotNull(currentToken);
            assertFalse(currentToken.isBlank());
            if (token == null) token = currentToken;
            assertTrue(token.equals(currentToken), "the same session must retain its security token");
            assertTrue(token.equals(result.getResponse().getHeader(SandboxSecurityFilter.TOKEN_HEADER)));
            assertTrue(doc.selectFirst("#chart-refresh form").attr("hx-headers")
                .equals("{\"" + SandboxSecurityFilter.TOKEN_HEADER + "\":\"" + token + "\"}"));
            if (dataset.equals("baseline")) {
                if (firstBaseline == null) firstBaseline = result.getResponse().getContentAsString();
                else assertTrue(firstBaseline.equals(result.getResponse().getContentAsString()),
                    "baseline HTML must be identical when the session and security token are reused");
            }

            var independent = mvc.perform(get("/demos/fragments/charts").param("dataset", dataset))
                .andExpect(status().isOk()).andReturn();
            var independentSession = (MockHttpSession) independent.getRequest().getSession(false);
            assertNotNull(independentSession);
            assertNotSame(session, independentSession);
            assertEquals(List.of(SandboxSecurityFilter.TOKEN_ATTRIBUTE),
                Collections.list(independentSession.getAttributeNames()));
            String independentToken = (String) independentSession.getAttribute(SandboxSecurityFilter.TOKEN_ATTRIBUTE);
            assertNotNull(independentToken);
            assertFalse(independentToken.isBlank());
            assertFalse(token.equals(independentToken), "independent sessions must have different security tokens");
            assertTrue(independentToken.equals(independent.getResponse().getHeader(SandboxSecurityFilter.TOKEN_HEADER)));
            Document independentDoc = Jsoup.parseBodyFragment(independent.getResponse().getContentAsString());
            assertTrue(independentDoc.selectFirst("#chart-refresh form").attr("hx-headers")
                .equals("{\"" + SandboxSecurityFilter.TOKEN_HEADER + "\":\"" + independentToken + "\"}"));
            assertEquals(dataset, independentDoc.selectFirst("#chart-refresh option[selected]").attr("value"));
            assertEquals(1, doc.select("#chart-refresh .sp-chart").size());
            assertEquals(1, independentDoc.select("#chart-refresh .sp-chart").size());
            assertEquals(chart.outerHtml(), independentDoc.selectFirst("#chart-refresh .sp-chart").outerHtml(),
                "chart geometry, palette, table data and layout must not depend on the security session");
        }
    }
}
