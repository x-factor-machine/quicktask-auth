package io.github.slashispy.quicktaskauth.api;

import io.github.slashispy.quicktaskauth.model.ErrorResponse;
import io.github.slashispy.quicktaskauth.model.TokenRequest;
import io.github.slashispy.quicktaskauth.model.TokenResponse;
import io.github.slashispy.quicktaskauth.service.ClientRegistry;
import io.github.slashispy.quicktaskauth.service.TokenService;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/v1/auth/token")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TokenResource {

    static final String CLIENT_CREDENTIALS = "client_credentials";

    private final ClientRegistry clients;
    private final TokenService tokens;

    public TokenResource(ClientRegistry clients, TokenService tokens) {
        this.clients = clients;
        this.tokens = tokens;
    }

    @POST
    public Response token(TokenRequest request) {
        if (request == null || blank(request.clientId()) || blank(request.clientSecret())) {
            return error(Response.Status.BAD_REQUEST, "invalid_request",
                    "client_id and client_secret are required");
        }
        if (!CLIENT_CREDENTIALS.equals(request.grantType())) {
            return error(Response.Status.BAD_REQUEST, "unsupported_grant_type",
                    "Only client_credentials is supported");
        }
        return clients.authenticate(request.clientId(), request.clientSecret())
                .map(userId -> Response.ok(new TokenResponse(
                        tokens.issue(userId), "Bearer", tokens.expiresInSeconds())).build())
                .orElseGet(() -> error(Response.Status.UNAUTHORIZED, "invalid_client",
                        "Invalid client credentials"));
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static Response error(Response.Status status, String code, String description) {
        return Response.status(status).entity(new ErrorResponse(code, description)).build();
    }
}
