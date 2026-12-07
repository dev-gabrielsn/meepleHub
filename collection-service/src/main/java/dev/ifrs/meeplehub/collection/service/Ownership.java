package dev.ifrs.meeplehub.collection.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import dev.ifrs.meeplehub.collection.exception.ForbiddenException;

@ApplicationScoped
public class Ownership {

    @Inject
    JsonWebToken jwt;

    public void requireLibraryOwner(Long userId) {
        if (!matches(userId)) {
            throw new ForbiddenException("Somente o proprietário pode acessar esta biblioteca.");
        }
    }

    public void requireRatingAuthor(Long userId) {
        if (!matches(userId)) {
            throw new ForbiddenException("Somente o autor pode alterar esta avaliação.");
        }
    }

    public void requireSelf(Long userId) {
        if (!matches(userId)) {
            throw new ForbiddenException("Somente o proprietário pode acessar este recurso.");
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
