package dev.ifrs.meeplehub.collection.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.smallrye.jwt.build.Jwt;

import dev.ifrs.meeplehub.collection.dto.LoginRequest;
import dev.ifrs.meeplehub.collection.dto.LoginResponse;
import dev.ifrs.meeplehub.collection.entity.User;
import dev.ifrs.meeplehub.collection.exception.UnauthorizedException;
import dev.ifrs.meeplehub.collection.observability.ServiceMetrics;

@ApplicationScoped
public class AuthService {

    private static final Logger LOG = Logger.getLogger(AuthService.class);
    private static final String ISSUER = "https://meeplehub";

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = User.find("email = ?1", request.email.trim()).firstResult();
        if (user == null || !BcryptUtil.matches(request.password, user.password)) {
            throw new UnauthorizedException("Credencial inválida.");
        }
        String userId = Long.toString(user.id);
        String token = Jwt.issuer(ISSUER)
                .subject(userId)
                .upn(userId)
                .preferredUserName(user.username)
                .groups(user.role.name())
                .expiresIn(3600)
                .sign();
        LoginResponse response = new LoginResponse();
        response.token = token;
        response.userId = user.id;
        response.role = user.role.name();
        LOG.infof("Login concluído userId=%d", user.id);
        metrics.operation("login");
        return response;
    }
}
