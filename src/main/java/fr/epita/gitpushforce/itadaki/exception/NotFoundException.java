package fr.epita.gitpushforce.itadaki.exception;

public class NotFoundException extends RuntimeException {

    public NotFoundException(String what, Object id) {
        super(what + " introuvable : " + id);
    }
}
