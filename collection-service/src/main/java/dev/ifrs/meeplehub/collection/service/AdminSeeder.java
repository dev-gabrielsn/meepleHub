package dev.ifrs.meeplehub.collection.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import org.jboss.logging.Logger;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.StartupEvent;

import dev.ifrs.meeplehub.collection.entity.Role;
import dev.ifrs.meeplehub.collection.entity.User;

@ApplicationScoped
public class AdminSeeder {

    static final String EMAIL = "admin@meeplehub.local";
    static final String USERNAME = "admin";
    static final String PASSWORD = "admin123";

    private static final Logger LOG = Logger.getLogger(AdminSeeder.class);

    void onStart(@Observes StartupEvent event) {
        QuarkusTransaction.requiringNew().run(this::seed);
    }

    private void seed() {
        if (User.count("email = ?1", EMAIL) > 0) {
            return;
        }
        User admin = new User();
        admin.username = USERNAME;
        admin.email = EMAIL;
        admin.password = BcryptUtil.bcryptHash(PASSWORD);
        admin.role = Role.ADMIN;
        admin.persist();
        LOG.info("Usuário admin de desenvolvimento criado.");
    }
}
