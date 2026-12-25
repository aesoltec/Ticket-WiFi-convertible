# Aide et FAQ — Ticket v2.0

## 1. Importer vos tickets

Depuis l'accueil, appuyez sur **Nouveau lot**. Choisissez un fichier PDF, CSV ou TXT, ou collez directement votre texte. Si vos tickets comportent plusieurs noms de Wi-Fi, durées, prix ou devises, l'application crée automatiquement un lot distinct par combinaison et vous les affiche dans l'aperçu avant enregistrement.

## 2. Enregistrer et générer le PDF

Chaque lot et ses tickets sont enregistrés dans une transaction locale Room. Si la génération PDF est annulée ou échoue (par exemple manque d'espace disque), vos tickets restent conservés : vous pouvez régénérer le PDF à tout moment depuis la fiche du lot sans réimporter le fichier.

## 3. Imprimer à 100 %

Les planches PDF sont calibrées au format **A4** (30, 50 ou 80 tickets par page). Dans le dialogue d'impression, sélectionnez toujours **Taille réelle / 100 %** (sans ajuster à la page) afin de conserver les dimensions de découpe et la lisibilité de la police à chasse fixe.

## 4. Impression principale et réimpression

- Le bouton **Imprimer** principal exclut automatiquement les tickets **Vendu** et **Annulé**.
- Lors d'une **Réimpression**, les tickets annulés sont exclus par défaut et leur statut n'est jamais modifié.
- Si l'option **DUPLICATA** est active, un filigrane apparaît sur la planche.
- Une impression n'est ajoutée à l'historique que si la tâche d'impression n'est ni annulée ni en échec.

## 5. Vente rapide et Tableau de bord

- Ouvrez un lot et appuyez sur **Vente rapide** pour marquer un ticket ou une plage (ex. `1 à 20`, `5-12`, `3, 7, 9`) comme **Vendu**, avec un nom de vendeur optionnel et la date/heure automatique.
- L'onglet **Stats** affiche le stock restant par Wi-Fi et durée, les ventes et recettes par jour / 7 jours / mois (par devise) et les alertes de stock faible.

## 6. Personnalisation par dossier Wi-Fi

Ouvrez un dossier Wi-Fi puis appuyez sur l'icône **Personnaliser** (palette) pour configurer :

- un logo local (via le sélecteur Android sans permission de stockage) ;
- un téléphone de contact affiché en en-tête de planche PDF ;
- des consignes de connexion en marge basse ;
- une adresse de portail hotspot optionnelle.

## 7. Sauvegarde, restauration et corbeille

- Exportez régulièrement une **sauvegarde JSON** depuis **Plus → Réglages**. Désinstaller l'application efface les données locales.
- Avant toute restauration, le fichier JSON est strictement vérifié (`app="Ticket"`, `version`, `wifis`, `lots`, `tickets` et cohérence des références) et une **sauvegarde interne de sécurité** est créée automatiquement.
- La **Corbeille** conserve les dossiers Wi-Fi et lots supprimés pendant 30 jours. Restaurer un dossier Wi-Fi ne restaure **jamais** un lot qui avait été supprimé séparément avant le dossier.

## Questions fréquentes

### Les caractères `0`/`O` et `1`/`l`/`I` sont-ils bien distingués ?
Oui. Les codes sont rendus avec **JetBrains Mono** (police libre à chasse fixe intégrée) et les ligatures désactivées (`'liga' off, 'clig' off, 'calt' off`).

### L'application a-t-elle besoin d'Internet ?
Non. Ticket v2.0 ne déclare aucune permission `INTERNET`.

### Comment activer ou désactiver la mention AESOLTEC AFRIQUE sur les PDF ?
Rendez-vous dans **Plus → Réglages** puis activez ou désactivez l'interrupteur **Mention AESOLTEC AFRIQUE en pied de PDF**.

### Que faire si j'oublie mon code PIN local ?
Le code PIN est stocké uniquement sous forme de hachage salé SHA-256 sur votre téléphone. Contactez le support AESOLTEC AFRIQUE muni de votre sauvegarde JSON pour obtenir de l'aide.
