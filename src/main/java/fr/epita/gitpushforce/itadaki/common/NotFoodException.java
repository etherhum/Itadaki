package fr.epita.gitpushforce.itadaki.common;

/** La photo ne montre pas de nourriture. */
public class NotFoodException extends RuntimeException {

    public NotFoodException(String description) {
        super("Aucun plat détecté sur la photo" + (description == null || description.isBlank() ? "." : " : " + description));
    }
}
