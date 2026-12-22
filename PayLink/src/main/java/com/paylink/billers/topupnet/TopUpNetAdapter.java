package com.paylink.billers.topupnet;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Adapter for TopUpNet (mobile top-up): REST and JSON, asynchronous.
 * ACCEPTED means the result will come later by callback, so it is PENDING.
 * Only ACCEPTED and REJECTED are trusted answers; anything else (timeout,
 * network error, HTTP error, unreadable JSON, unknown status) is UNKNOWN,
 * because TopUpNet may have received the payment.
 */
public class TopUpNetAdapter implements BillerAdapter {

    private static final int HTTP_OK = 200;

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newHttpClient();

    public TopUpNetAdapter(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
    }

    @Override
    public BillInfo inquire(BillInquiry inquiry) {
        throw new UnsupportedOperationException("TopUpNet has no bill inquiry");
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        try {
            HttpResponse<String> response =
                    postJson("/topup", TopUpNetJson.topUpRequest(payment));
            if (response.statusCode() != HTTP_OK) {
                return BillerOutcome.UNKNOWN;
            }
            return TopUpNetJson.status(response.body())
                    .map(TopUpNetAdapter::outcomeOf)
                    .orElse(BillerOutcome.UNKNOWN);
        } catch (IOException e) {
            return BillerOutcome.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return BillerOutcome.UNKNOWN;
        }
    }

    private HttpResponse<String> postJson(String path, String body)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static BillerOutcome outcomeOf(TopUpNetStatus status) {
        return switch (status) {
            case ACCEPTED -> BillerOutcome.PENDING;
            case REJECTED -> BillerOutcome.REFUSED;
        };
    }
}