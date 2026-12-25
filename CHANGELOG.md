# Journal des modifications (Changelog)

## Version 2.0 (`versionCode = 2`)

### Corrections (1 à 10)
1. **Import** : création automatique d'un lot distinct par combinaison `(nom Wi-Fi, durée, prix, devise)` avec aperçu avant enregistrement.
2. **Restauration JSON** : rejet strict de tout JSON sans `app="Ticket"`, `version`, `wifis`, `lots`, `tickets` ou avec références cassées ; sauvegarde interne de sécurité créée avant remplacement.
3. **Impression** : enregistrement dans l'historique uniquement si la tâche d'impression (`PrintJob`) n'est ni annulée ni en échec.
4. **Bouton Imprimer principal** : exclusion des tickets `VENDU` et `ANNULE`, marquage `DUPLICATA` automatique en cas de réimpression si l'option est active.
5. **Réimpression** : exclusion par défaut des tickets `ANNULE` et conservation stricte de leur statut.
6. **Transaction Room & PDF** : enregistrement du lot et des tickets dans une transaction atomique `@Transaction` ; si le PDF échoue ou est annulé, possibilité de le régénérer sans réimporter.
7. **Rendu PDF des codes** : désactivation des ligatures (`'liga' off, 'clig' off, 'calt' off`) et police libre à chasse fixe **JetBrains Mono** distinguant `0`/`O` et `1`/`l`/`I`.
8. **Migrations Room** : suppression complète de `fallbackToDestructiveMigration` et ajout de `MIGRATION_2_3` (`version = 3`) préservant toutes les données existantes.
9. **Recherche paginée** : suppression de la troncature silencieuse à 500 résultats, ajout du compteur total réel et du bouton « Charger plus » par tranches de 50 tickets.
10. **Corbeille** : ajout de `trashedWithWifi` sur les lots pour garantir que la restauration d'un dossier Wi-Fi ne restaure jamais un lot mis à la corbeille séparément auparavant.

### Nouveautés v2.0
- **Tableau de bord (onglet Stats)** : stock restant par Wi-Fi et durée, ventes et recettes par jour / 7 jours / mois / cumulé (par devise), alertes de stock faible configurables, rappel de sauvegarde JSON, exports CSV.
- **Vente rapide** : marquage d'un ticket ou d'une plage (ex. `1 à 20`) comme `Vendu` avec vendeur optionnel et horodatage.
- **Personnalisation par Wi-Fi** : logo local via `PickVisualMedia` (sans permission stockage), téléphone, consignes de connexion et URL du portail hotspot.
- **Verrouillage optionnel par code PIN** : hachage salé SHA-256 stocké localement dans DataStore.
- **Menu Plus & identité AESOLTEC AFRIQUE** : écrans À propos, Nos services (avec demande de devis préremplie), Contact (appel, SMS, WhatsApp, e-mail, partage fiche), Aide & FAQ, Contrat de licence et Charte de confidentialité.
- **Écran splash** et acceptation initiale de la licence non bloquante lors d'une mise à jour avec données existantes.
- **Mention discrète PDF** : `AESOLTEC AFRIQUE — +226 54 94 78 78` dans la marge basse, activable/désactivable dans Réglages.
- **Sauvegardes JSON v3** : inclut les champs v2 optionnels tout en restant compatible avec les sauvegardes v1/v2.

## Version 1.0 (`versionCode = 1`)
- Version initiale hors ligne : import PDF/CSV/TXT, dossiers Wi-Fi, génération PDF A4 (30/50/80 tickets), historique d'impression, recherche globale, export CSV, sauvegarde/restauration JSON, corbeille 30 jours.
