package io.github.lear111.quizforge.auth.web;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class RequestSource {

    private final String trustedProxy;

    RequestSource(@Value("${quizforge.auth.trusted-proxy:}") String trustedProxy) {
        this.trustedProxy = trustedProxy;
    }

    String address(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (trustedProxy.isBlank() || forwarded == null || !forwarded.matches("[0-9A-Fa-f.:]{2,45}")) {
            return peer;
        }
        try {
            InetAddress incoming = InetAddress.getByName(peer);
            if (Arrays.asList(InetAddress.getAllByName(trustedProxy)).contains(incoming)) {
                return forwarded;
            }
        } catch (UnknownHostException exception) {
            // The socket peer remains the source until the configured proxy is resolvable.
        }
        return peer;
    }
}
