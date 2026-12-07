package dev.ifrs.meeplehub.collection.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import io.quarkus.elytron.security.common.BcryptUtil;

import dev.ifrs.meeplehub.collection.dto.UserRequest;
import dev.ifrs.meeplehub.collection.dto.UserResponse;
import dev.ifrs.meeplehub.collection.entity.Role;
import dev.ifrs.meeplehub.collection.entity.User;
import dev.ifrs.meeplehub.collection.exception.BadRequestException;
import dev.ifrs.meeplehub.collection.exception.ConflictException;
import dev.ifrs.meeplehub.collection.exception.NotFoundException;
import dev.ifrs.meeplehub.collection.observability.ServiceMetrics;

@ApplicationScoped
public class UserService {

    private static final Logger LOG = Logger.getLogger(UserService.class);

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public UserResponse create(UserRequest request) {
        String username = required(request.username, "O username é obrigatório.");
        String email = required(request.email, "O email é obrigatório.");
        if (User.count("username = ?1", username) > 0) {
            throw new ConflictException("O username já está em uso.");
        }
        if (User.count("email = ?1", email) > 0) {
            throw new ConflictException("O email já está em uso.");
        }
        User user = new User();
        user.username = username;
        user.email = email;
        user.password = BcryptUtil.bcryptHash(request.password);
        user.role = Role.USER;
        user.persist();
        LOG.infof("Cadastro de usuário concluído id=%d", user.id);
        metrics.operation("create-user");
        return toResponse(user);
    }

    @Transactional
    public UserResponse get(Long id) {
        return toResponse(findRequired(id));
    }

    public static UserResponse toResponse(User user) {
        UserResponse response = new UserResponse();
        response.id = user.id;
        response.username = user.username;
        response.email = user.email;
        response.role = user.role.name();
        return response;
    }

    private User findRequired(Long id) {
        User user = User.findById(id);
        if (user == null) {
            throw new NotFoundException("Usuário não encontrado.");
        }
        return user;
    }

    private String required(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(message);
        }
        return value.trim();
    }
}
