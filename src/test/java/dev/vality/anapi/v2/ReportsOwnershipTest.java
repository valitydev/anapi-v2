package dev.vality.anapi.v2;

import dev.vality.anapi.v2.config.AbstractKeycloakOpenIdAsWiremockConfig;
import dev.vality.anapi.v2.service.DominantService;
import dev.vality.anapi.v2.testutil.OpenApiUtil;
import dev.vality.anapi.v2.testutil.RandomUtil;
import dev.vality.bouncer.base.Entity;
import dev.vality.bouncer.decisions.ArbiterSrv;
import dev.vality.bouncer.decisions.Context;
import dev.vality.orgmanagement.AuthContextProviderSrv;
import dev.vality.reporter.FileMeta;
import dev.vality.reporter.ReportNotFound;
import dev.vality.reporter.ReportingSrv;
import lombok.SneakyThrows;
import org.apache.thrift.TDeserializer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Set;

import static dev.vality.anapi.v2.testutil.MagistaUtil.createContextFragment;
import static dev.vality.anapi.v2.testutil.MagistaUtil.createJudgementAllowed;
import static dev.vality.anapi.v2.testutil.ReporterUtil.createReport;
import static dev.vality.anapi.v2.testutil.ReporterUtil.createSearchReportsResponse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "service.bouncer.auth.enabled=true")
class ReportsOwnershipTest extends AbstractKeycloakOpenIdAsWiremockConfig {

    private static final String OWN_PARTY = "own-party";
    private static final String OTHER_PARTY = "other-party";

    @MockitoBean
    public DominantService dominantService;
    @MockitoBean
    public AuthContextProviderSrv.Iface orgManagerClient;
    @MockitoBean
    public ArbiterSrv.Iface bouncerClient;
    @MockitoBean
    private ReportingSrv.Iface reporterClient;
    @Autowired
    private MockMvc mvc;

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder builder) {
        return builder.header("Authorization", "Bearer " + generateSimpleJwt())
                .header("X-Request-ID", RandomUtil.randomRequestId());
    }

    @Test
    @SneakyThrows
    void getReportOfAnotherPartyIsNotFound() {
        when(reporterClient.getReport(42L)).thenReturn(createReport(42L).setPartyId(OTHER_PARTY));
        mvc.perform(withAuth(get("/lk/v2/reports/{reportID}", 42)).param("partyID", OWN_PARTY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Report not found"));
        verifyNoInteractions(bouncerClient);
    }

    @Test
    @SneakyThrows
    void cancelReportOfAnotherPartyIsNotFound() {
        when(reporterClient.getReport(42L)).thenReturn(createReport(42L).setPartyId(OTHER_PARTY));
        mvc.perform(withAuth(post("/lk/v2/reports/{reportID}/cancel", 42)).param("partyID", OWN_PARTY))
                .andExpect(status().isNotFound());
        verify(reporterClient, never()).cancelReport(any(Long.class));
        verifyNoInteractions(bouncerClient);
    }

    @Test
    @SneakyThrows
    void downloadFileOfAnotherPartyIsNotFound() {
        when(reporterClient.getReport(42L)).thenReturn(createReport(42L).setPartyId(OTHER_PARTY)
                .setFiles(List.of(new FileMeta().setFileId("other-file"))));
        mvc.perform(withAuth(get("/lk/v2/reports/{reportID}/files/{fileID}/download", 42, "other-file"))
                        .param("partyID", OWN_PARTY))
                .andExpect(status().isNotFound());
        verify(reporterClient, never()).generatePresignedUrl(any(), any());
        verifyNoInteractions(bouncerClient);
    }

    @Test
    @SneakyThrows
    void downloadFileNotBelongingToReportIsNotFound() {
        when(reporterClient.getReport(7L)).thenReturn(createReport(7L).setPartyId(OWN_PARTY)
                .setFiles(List.of(new FileMeta().setFileId("own-file"))));
        mvc.perform(withAuth(get("/lk/v2/reports/{reportID}/files/{fileID}/download", 7, "other-file"))
                        .param("partyID", OWN_PARTY))
                .andExpect(status().isNotFound());
        verify(reporterClient, never()).generatePresignedUrl(any(), any());
    }

    @Test
    @SneakyThrows
    void missingReportIsNotFound() {
        when(reporterClient.getReport(404L)).thenThrow(new ReportNotFound());
        mvc.perform(withAuth(get("/lk/v2/reports/{reportID}", 404)).param("partyID", OWN_PARTY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Report not found"));
    }

    @Test
    @SneakyThrows
    void bouncerReceivesStoredReportOwnerShopAndFiles() {
        when(orgManagerClient.getUserContext(any())).thenReturn(createContextFragment());
        when(bouncerClient.judge(any(), any())).thenReturn(createJudgementAllowed());
        when(reporterClient.getReport(8L)).thenReturn(createReport(8L).setPartyId(OWN_PARTY)
                .setShopId("shop-A").setFiles(List.of(new FileMeta().setFileId("f1"))));
        when(reporterClient.generatePresignedUrl(any(), any())).thenReturn("url");
        mvc.perform(withAuth(get("/lk/v2/reports/{reportID}/files/{fileID}/download", 8, "f1"))
                        .param("partyID", OWN_PARTY))
                .andExpect(status().isOk());
        var report = anapiFragment().getReports().getReport();
        assertEquals(OWN_PARTY, report.getParty().getId());
        assertEquals("shop-A", report.getShop().getId());
        assertEquals(Set.of(new Entity().setId("f1")), report.getFiles());
    }

    @Test
    @SneakyThrows
    void createReportPassesShopToBouncer() {
        when(orgManagerClient.getUserContext(any())).thenReturn(createContextFragment());
        when(bouncerClient.judge(any(), any())).thenReturn(createJudgementAllowed());
        when(reporterClient.createReport(any(), any())).thenReturn(5L);
        when(reporterClient.getReport(5L)).thenReturn(createReport(5L));
        mvc.perform(withAuth(post("/lk/v2/reports"))
                        .params(OpenApiUtil.getCreateReportRequiredParams())
                        .param("shopID", "shop-B")
                        .contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isCreated());
        assertEquals("shop-B", anapiFragment().getAnapi().getOp().getShop().getId());
    }

    @Test
    @SneakyThrows
    void searchReportsReturnsContinuationTokenFromReporter() {
        when(dominantService.getShopIds(any(), any())).thenReturn(List.of("shop-A"));
        when(orgManagerClient.getUserContext(any())).thenReturn(createContextFragment());
        when(bouncerClient.judge(any(), any())).thenReturn(createJudgementAllowed());
        when(reporterClient.getReports(any())).thenReturn(
                createSearchReportsResponse().setContinuationToken("next-page"));
        mvc.perform(withAuth(get("/lk/v2/reports"))
                        .params(OpenApiUtil.getSearchReportsRequiredParams())
                        .param("continuationToken", "current-page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.continuationToken").value("next-page"));
    }

    @SneakyThrows
    private dev.vality.bouncer.context.v1.ContextFragment anapiFragment() {
        var captor = ArgumentCaptor.forClass(Context.class);
        verify(bouncerClient).judge(any(), captor.capture());
        var fragment = new dev.vality.bouncer.context.v1.ContextFragment();
        new TDeserializer().deserialize(fragment, captor.getValue().getFragments().get("anapi").getContent());
        return fragment;
    }
}
