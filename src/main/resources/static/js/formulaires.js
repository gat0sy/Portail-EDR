/*
 * Petits comportements d'affichage des formulaires, sans bibliotheque.
 * Rien n'en depend : sans JavaScript, les formulaires restent complets et le serveur verifie tout.
 *   1. Zones de fichier (nouvelle demande, resultat du conservateur) : nom et taille du fichier choisi.
 *   2. Bureau d'affectation (profils) : affiche seulement pour le role Conservateur.
 */
(function () {
    'use strict';

    function taille(octets) {
        if (octets < 1024 * 1024) {
            return Math.max(1, Math.round(octets / 1024)) + ' Ko';
        }
        return (octets / (1024 * 1024)).toFixed(1).replace('.', ',') + ' Mo';
    }

    // 1. <label class="drop" data-fichier> : un champ fichier, un texte "vide", un texte "choisi"
    document.querySelectorAll('[data-fichier]').forEach(function (zone) {
        var champ = zone.querySelector('input[type="file"]');
        var vide = zone.querySelector('.drop-vide');
        var choisi = zone.querySelector('.drop-choisi');

        function afficher() {
            var fichier = champ.files && champ.files[0];
            zone.classList.toggle('choisi', Boolean(fichier));
            vide.hidden = Boolean(fichier);
            choisi.hidden = !fichier;
            if (fichier) {
                var nom = choisi.querySelector('.drop-nom');
                nom.textContent = fichier.name;
                // un nom long est raccourci a l'ecran (CSS) : le nom complet reste au survol
                nom.title = fichier.name;
                choisi.querySelector('.drop-taille').textContent = taille(fichier.size);
            }
        }

        champ.addEventListener('change', afficher);
        // le navigateur peut garder un fichier deja choisi (retour arriere)
        afficher();
    });

    // 2. data-bureau-conservateur="<id du select du role>"
    document.querySelectorAll('[data-bureau-conservateur]').forEach(function (bloc) {
        var role = document.getElementById(bloc.getAttribute('data-bureau-conservateur'));
        if (!role) {
            return;
        }

        function afficher() {
            bloc.hidden = role.value !== 'CONSERVATEUR';
        }

        role.addEventListener('change', afficher);
        afficher();
    });
})();
