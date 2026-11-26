package com.gremlinkitchen.backend.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.model.Profile;
import com.gremlinkitchen.backend.repository.ProfileRepository;

/**
 * Lit et remplace le profil de l'utilisatrice (allergènes). Point d'entrée destiné à être injecté
 * par d'autres fonctionnalités (ex. génération de recettes) : toutes les règles vivent ici.
 */
@Service
public class ProfileService {

    private static final int MAX_ALLERGENS = 20;
    private static final int MAX_ALLERGEN_CODE_POINTS = 50;

    private final ProfileRepository repository;

    ProfileService(ProfileRepository repository) {
        this.repository = repository;
    }

    /**
     * Renvoie le profil mémorisé, ou une liste vide s'il n'y en a pas encore (aucune ligne créée).
     *
     * @throws ProfileUnreadableException si l'accès aux données échoue ou si le contenu mémorisé est incohérent
     *                                    (élément vide ou sans caractère alphanumérique, trop long, trop d'éléments)
     */
    @Transactional(readOnly = true)
    public ProfileDto readProfile() {
        List<String> stored;
        try {
            stored = repository.findById(Profile.SINGLE_ID).map(Profile::getAllergens).orElse(List.of());
        } catch (DataAccessException exception) {
            throw new ProfileUnreadableException("Le profil est illisible.", exception);
        }
        requireConsistent(stored);
        return ProfileDto.ofNames(stored);
    }

    /**
     * Remplace en bloc la liste d'allergènes : validation du brut, puis nettoyage (vides ignorés),
     * normalisation et fusion des doublons en gardant l'ordre de première apparition.
     *
     * @return le profil tel que mémorisé
     * @throws InvalidProfileException    si la demande ne respecte pas le contrat (dont un nom non vide sans
     *                                    caractère alphanumérique) ; le profil reste inchangé
     * @throws ProfileUnreadableException si l'accès aux données échoue
     */
    @Transactional
    public ProfileDto replaceProfile(ProfileDto request) {
        List<String> normalized = normalize(validate(request));
        try {
            Profile profile = repository.findById(Profile.SINGLE_ID).orElseGet(Profile::empty);
            profile.replaceAllergens(normalized);
            return ProfileDto.ofNames(repository.saveAndFlush(profile).getAllergens());
        } catch (DataAccessException exception) {
            throw new ProfileUnreadableException("Le profil est illisible.", exception);
        }
    }

    private static List<String> validate(ProfileDto request) {
        if (request == null || request.allergens() == null) {
            throw new InvalidProfileException("La liste des allergènes est absente.");
        }
        if (request.allergens().size() > MAX_ALLERGENS) {
            throw new InvalidProfileException("Au plus " + MAX_ALLERGENS + " allergènes sont acceptés.");
        }
        List<String> texts = new ArrayList<>();
        for (Object element : request.allergens()) {
            if (!(element instanceof String text)) {
                throw new InvalidProfileException("Chaque allergène doit être un texte.");
            }
            if (text.codePointCount(0, text.length()) > MAX_ALLERGEN_CODE_POINTS) {
                throw new InvalidProfileException(
                        "Un allergène contient au plus " + MAX_ALLERGEN_CODE_POINTS + " caractères.");
            }
            texts.add(text);
        }
        return texts;
    }

    /**
     * Les éléments vides ou blancs sont ignorés ; un élément non blanc qui ne contient aucun caractère
     * alphanumérique latin (ex. « 花生 », « !! ») serait sinon perdu sans prévenir : il est refusé.
     */
    private static List<String> normalize(List<String> texts) {
        Set<String> unique = new LinkedHashSet<>();
        for (String text : texts) {
            if (text.isBlank()) {
                continue;
            }
            List<String> tokens = IngredientNameNormalizer.tokens(text);
            if (tokens.isEmpty()) {
                throw new InvalidProfileException("Un allergène doit contenir au moins une lettre ou un chiffre latin.");
            }
            unique.add(String.join(" ", tokens));
        }
        return List.copyOf(unique);
    }

    /** Un profil mémorisé que les règles d'écriture n'auraient pas produit ne doit jamais être utilisé à moitié. */
    private static void requireConsistent(List<String> stored) {
        if (stored.size() > MAX_ALLERGENS) {
            throw new ProfileUnreadableException("Le profil mémorisé contient trop d'allergènes.");
        }
        for (String allergen : stored) {
            boolean tooLong = allergen.codePointCount(0, allergen.length()) > MAX_ALLERGEN_CODE_POINTS;
            if (tooLong || allergen.isBlank() || IngredientNameNormalizer.tokens(allergen).isEmpty()) {
                throw new ProfileUnreadableException("Le profil mémorisé contient un allergène inexploitable.");
            }
        }
    }
}
