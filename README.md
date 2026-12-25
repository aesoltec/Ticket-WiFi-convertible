# Ticket — Version 2.0

**Développé par AESOLTEC AFRIQUE** (Ouagadougou, Burkina Faso)

Application Android native (Kotlin, Jetpack Compose, Material 3, Room, DataStore) dédiée à l'importation, la mise en page PDF A4, l'impression, le suivi des ventes et l'archivage **100 % hors ligne** de tickets Wi-Fi.

## Caractéristiques principales

- **100 % hors ligne** : aucune permission `INTERNET`, aucun compte, aucun serveur distant.
- **Import multi-formats** (PDF, CSV, TXT, collage texte) avec séparation automatique en lots distincts par combinaison `(nom Wi-Fi, durée, prix, devise)` et aperçu avant enregistrement.
- **Enregistrement atomique Room** : si la génération PDF échoue ou est annulée, le lot reste conservé et peut être régénéré sans réimporter.
- **Planches PDF A4 calibrées** (30, 50 ou 80 tickets/page) avec police libre à chasse fixe **JetBrains Mono** et ligatures désactivées (`'liga' off, 'clig' off, 'calt' off`) pour distinguer clairement `0`/`O` et `1`/`l`/`I`.
- **Impression fiable** : une impression n'est enregistrée dans l'historique que si la tâche d'impression n'est ni annulée ni en échec. Le bouton principal exclut les tickets `Vendu` et `Annulé`.
- **Réimpression contrôlée** : exclut par défaut les tickets annulés, ne modifie jamais leur statut et marque `DUPLICATA` lorsque l'option est active.
- **Tableau de bord** : stock restant par Wi-Fi et durée, ventes et recettes par jour / 7 jours / mois, alertes de stock faible et exports CSV.
- **Vente rapide** : marquage rapide d'un ticket ou d'une plage (ex. `1 à 20`) comme `Vendu` avec vendeur et horodatage.
- **Personnalisation par Wi-Fi** : logo local (via le sélecteur Android sans permission de stockage), téléphone, consignes de connexion et URL du portail hotspot.
- **Sécurité & durabilité** : sauvegardes JSON vérifiées (sauvegarde interne de sécurité avant toute restauration), migrations Room sans effacement (`MIGRATION_1_2`, `MIGRATION_2_3`), corbeille 30 jours, verrouillage optionnel par code PIN salé (SHA-256).
- **Mention discrète activable** : pied de marge PDF « `AESOLTEC AFRIQUE — +226 54 94 78 78` » désactivable dans Réglages.

## Compilation locale

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

L'APK debug généré par Gradle est produit dans `app/build/outputs/apk/debug/app-debug.apk`.
Un workflow GitHub Actions (`.github/workflows/android-ci.yml`) exécute les tests et génère l'APK debug ainsi que l'APK release signé lorsque les secrets GitHub de signature sont configurés.

## Limites connues et transparence

- L'extraction binaire Skia `ToUnicode` d'un PDF réel n'est pas testable dans l'environnement JVM Robolectric (`PdfDocument` lève une limitation native) ; le test vérifie les chaînes exactes dessinées, les options `fontFeatureSettings` et les tables de la police TTF.
- Le verrouillage par empreinte biométrique n'est pas inclus dans cette version (`androidx.biometric` non intégré) ; le verrouillage local repose sur un code PIN optionnel (SHA-256 salé).

## Documentation

- [Guide d'aide et FAQ](AIDE.md)
- [À propos](A_PROPOS.md)
- [Contact](CONTACT.md)
- [Contrat de licence](CONTRAT.md) *(à faire valider par un juriste au Burkina Faso)*
- [Charte d'utilisation et confidentialité](CHARTE.md) *(à faire valider par un juriste au Burkina Faso)*
- [Journal des modifications](CHANGELOG.md)
