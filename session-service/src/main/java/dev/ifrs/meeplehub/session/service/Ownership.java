package dev.ifrs.meeplehub.session.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import dev.ifrs.meeplehub.session.exception.ForbiddenException;
import dev.ifrs.meeplehub.session.exception.UnauthorizedException;

@ApplicationScoped
public class Ownership {

    @Inject
    JsonWebToken jwt;

    public long currentUserId() {
        if (jwt == null || jwt.getSubject() == null) {
            throw new UnauthorizedException("Não autenticado.");
        }
        try {
            return Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new UnauthorizedException("Não autenticado.");
        }
    }

    public void requireSelf(Long userId) {
        if (!matches(userId)) {
            throw new ForbiddenException("Somente o próprio usuário pode acessar este recurso.");
        }
    }

    public void requireSessionOwner(Long ownerId) {
        if (!matches(ownerId)) {
            throw new ForbiddenException("Somente o responsável pela partida pode alterá-la.");
        }
    }

    private boolean matches(Long userId) {
        if (userId == null || jwt == null || jwt.getSubject() == null) {
            return false;
        }
        try {
            return userId.longValue() == Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}
