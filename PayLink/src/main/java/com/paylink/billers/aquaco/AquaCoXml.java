package com.paylink.billers.aquaco;

import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillerPayment;
import java.util.Optional;

/**
 * Builds and reads the XML that AquaCo speaks. Customer input is always
 * escaped before it goes into the request.
 */
final class AquaCoXml {

    private AquaCoXml() {
    }

    static String payRequest(BillerPayment payment) {
        return "<PayRequest>"
                + element("Reference", payment.reference().value())
                + element("AccountNumber", payment.billerAccountRef())
                + element("Amount", payment.amount().amount().toPlainString())
                + "</PayRequest>";
    }

    static String inquiryRequest(BillInquiry inquiry) {
        return "<InquiryRequest>"
                + element("AccountNumber", inquiry.billerAccountRef())
                + "</InquiryRequest>";
    }

    static Optional<String> resultCode(String xml) {
        return textOf(xml, "ResultCode");
    }

    static Optional<String> amountDue(String xml) {
        return textOf(xml, "AmountDue");
    }

    private static Optional<String> textOf(String xml, String name) {
        String open = "<" + name + ">";
        int start = xml.indexOf(open);
        int end = xml.indexOf("</" + name + ">");
        if (start < 0 || end < start) {
            return Optional.empty();
        }
        return Optional.of(xml.substring(start + open.length(), end).trim());
    }

    private static String element(String name, String value) {
        return "<" + name + ">" + escape(value) + "</" + name + ">";
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}