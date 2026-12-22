package com.paylink.billers.topupnet;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receives the callbacks TopUpNet sends after answering ACCEPTED.
 * A readable callback is answered 200. An unreadable one is answered 400 and
 * is not passed on, so the payment stays PENDING.
 */
@RestController
public class TopUpNetCallbackController {

    private final TopUpNetCallbackHandler handler;

    public TopUpNetCallbackController(TopUpNetCallbackHandler handler) {
        this.handler = handler;
    }

    @PostMapping("/callbacks/topupnet")
    public ResponseEntity<Void> receive(@RequestBody String body) {
        return handler.handle(body)
                ? ResponseEntity.ok().build()
                : ResponseEntity.badRequest().build();
    }
}
