package com.paylink.billers.topupnet;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TopUpNetCallbackController.class)
class TopUpNetCallbackControllerTest {

    private static final String BODY = "{\"reference\":\"PAY-0001\",\"status\":\"SUCCESS\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TopUpNetCallbackHandler handler;

    @Test
    void aReadableCallbackIsPassedToTheHandlerAndAnswered200() throws Exception {
        when(handler.handle(BODY)).thenReturn(true);

        mvc.perform(post("/callbacks/topupnet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk());

        verify(handler).handle(BODY);
    }

    @Test
    void anUnreadableCallbackIsAnswered400() throws Exception {
        when(handler.handle("garbage")).thenReturn(false);

        mvc.perform(post("/callbacks/topupnet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("garbage"))
                .andExpect(status().isBadRequest());
    }
}