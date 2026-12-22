package com.paylink.billers.aquaco;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.shared.Money;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Adapter for AquaCo (water bills): SOAP-style XML over HTTP.
 * For a payment, an answer that cannot be trusted (timeout, network error,
 * HTTP error, unreadable XML) is UNKNOWN, because AquaCo may have received it.
 * For an inquiry nothing has moved, so such an answer is BillerUnavailableException.
 */
public class AquaCoAdapter implements BillerAdapter {

    private static final String SUCCESS_CODE = "00";
    private static final String NOT_FOUND_CODE = "E101";
    private static final int HTTP_OK = 200;

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newHttpClient();

    public AquaCoAdapter(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
    }

    @Override
    public BillInfo inquire(BillInquiry inquiry) {
        String account = inquiry.billerAccountRef();
        try {
            HttpResponse<String> response =
                    postXml("/inquiry", AquaCoXml.inquiryRequest(inquiry));
            if (response.statusCode() != HTTP_OK) {
                throw new BillerUnavailableException(
                        "AquaCo answered HTTP " + response.statusCode());
            }
            String code = AquaCoXml.resultCode(response.body())
                    .orElseThrow(() -> new BillerUnavailableException(
                            "AquaCo answer has no ResultCode"));
            if (NOT_FOUND_CODE.equals(code)) {
                throw new BillNotFoundException(account);
            }
            if (!SUCCESS_CODE.equals(code)) {
                throw new BillerUnavailableException("AquaCo answered code " + code);
            }
            String amount = AquaCoXml.amountDue(response.body())
                    .orElseThrow(() -> new BillerUnavailableException(
                            "AquaCo answer has no AmountDue"));
            return new BillInfo(account, parseMoney(amount));
        } catch (IOException e) {
            throw new BillerUnavailableException("AquaCo did not answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BillerUnavailableException("AquaCo call interrupted", e);
        }
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        try {
            HttpResponse<String> response = postXml("/pay", AquaCoXml.payRequest(payment));
            if (response.statusCode() != HTTP_OK) {
                return BillerOutcome.UNKNOWN;
            }
            return AquaCoXml.resultCode(response.body())
                    .map(code -> SUCCESS_CODE.equals(code)
                            ? BillerOutcome.CONFIRMED
                            : BillerOutcome.REFUSED)
                    .orElse(BillerOutcome.UNKNOWN);
        } catch (IOException e) {
            return BillerOutcome.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return BillerOutcome.UNKNOWN;
        }
    }

    private HttpResponse<String> postXml(String path, String body)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Content-Type", "text/xml")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static Money parseMoney(String amount) {
        try {
            return Money.of(amount);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new BillerUnavailableException("AquaCo sent an invalid amount", e);
        }
    }
}