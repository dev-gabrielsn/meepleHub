package dev.ifrs.meeplehub.collection.exception;

public class DependencyUnavailableException extends RuntimeException {

    public DependencyUnavailableException(String dependency, Throwable cause) {
        super("O serviço " + dependency + " está indisponível.", cause);
    }
}
