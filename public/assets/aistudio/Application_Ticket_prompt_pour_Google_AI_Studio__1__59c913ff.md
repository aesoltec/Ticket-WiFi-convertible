# Application Ticket : prompt pour Google AI Studio

Préparé avec Claude, 25 décembre 2026

## Mode d’emploi

1. Ouvrez Google AI Studio, menu **Build**, et choisissez **Android app** avant de saisir le prompt (le choix par défaut est une application web).
2. Collez le **prompt principal** ci-dessous.
3. Testez avec vos 18 tickets, puis avec 500, avant d’envoyer les prompts d’amélioration **un par un**.

## Prompt principal

```
Tu es un développeur Android senior. Crée une application Android native (Kotlin, Jetpack Compose, Material 3) nommée « Ticket ». Interface entièrement en français. Elle fonctionne 100 % hors ligne : aucune connexion, aucun compte, aucun service cloud, aucune API d’IA.

OBJECTIF
Convertir des codes de tickets Wi-Fi (générés par Mikhmon / MikroTik) en PDF prêts à imprimer, et les archiver dans des dossiers portant le nom de chaque Wi-Fi.

BASE DE DONNÉES (Room)
- Wifi : id, nom (unique), préfixe de dossier, date de création.
- Lot (sous-dossier d’un Wifi) : id, wifiId, nom, durée, prix, devise (CFA par défaut), date et heure de création, date du dernier PDF, chemin du PDF, nombre de tickets, nombre d’impressions, note.
- Ticket : id, lotId, numéro, code, statut (disponible, imprimé, vendu, annulé).
Prévois des index sur le code, le wifiId et la date.

IMPORTATION
1. Coller un texte au format suivant, répété pour chaque ticket :
SOUL RESTO 1[1]
Code Ticket
3h12utn379
3h CFA 100.00
Détecte automatiquement le nom du Wi-Fi, le numéro, le code, la durée et le prix. Tolère les lignes vides et les espaces en trop.
2. Importer un fichier TXT ou CSV.
3. Coller une simple liste de codes (un par ligne), puis saisir nom, durée et prix.
Avant d’enregistrer, affiche un aperçu : nombre de tickets détectés, lignes non reconnues, numéros manquants, doublons dans le lot et codes déjà présents en base. Ne jamais ignorer une ligne en silence.

GÉNÉRATION PDF (android.graphics.pdf.PdfDocument, texte vectoriel)
- Format A4 portrait, marges 7 mm.
- Modèle par défaut : 5 colonnes x 10 lignes = 50 tickets par page (500 tickets = 10 pages). Ticket d’environ 38 x 27 mm, espacement 1,5 mm.
- Contenu : nom du Wi-Fi en gras à gauche, numéro [n] à droite, trait, « Code Ticket », code en gras dans un cadre, puis « durée devise prix » dans un second cadre.
- Réduire la police si un nom ou un code est trop long ; aucun débordement.
- Traiter jusqu’à 2 000 tickets en arrière-plan (coroutines) avec barre de progression, page par page, sans bloquer l’interface.
- Nom du fichier : NomWifi_durée_AAAA-MM-JJ_HHmm.pdf
- Enregistrement dans Documents/Ticket/NomWifi/ via MediaStore.

ÉCRANS
1. Accueil : liste des dossiers Wi-Fi avec nombre de lots, de tickets et date du dernier PDF ; bouton « Nouveau lot ».
2. Dossier Wi-Fi : liste des lots, du plus récent au plus ancien.
3. Détail d’un lot : aperçu du PDF, Imprimer (PrintManager), Partager, Réimprimer tout, une page ou une plage de numéros (ex. 12 à 40), ou une sélection.
4. Recherche globale : par code (même partiel), nom de Wi-Fi ou nom de lot.
5. Filtres combinables : Wi-Fi, période (aujourd’hui, 7 jours, mois, dates au choix), durée, prix, statut. Tri par date, nom ou quantité.
6. Réglages : devise, modèle par défaut, sauvegarde et restauration.

RÈGLES
- La réimpression reprend exactement les mêmes codes et numéros et marque les pages « DUPLICATA » si l’option est activée.
- Prévenir avant de réimprimer des tickets marqués vendus et les exclure par défaut.
- Supprimer un dossier ou un lot demande une confirmation et passe par une corbeille (30 jours).
- Si le PDF a été effacé du téléphone, le régénérer depuis la base.
- Sauvegarde et restauration complètes dans un fichier JSON choisi par l’utilisateur.

QUALITÉ
Architecture MVVM, code organisé par fonctionnalité, gestion des erreurs avec messages clairs, thème clair et sombre, gros boutons. Ajoute des tests pour l’analyse du texte et la pagination (50 tickets = 1 page, 51 = 2, 500 = 10). Aucune donnée fictive dans la version finale.

Commence par me présenter un plan court, puis construis l’application complète.
```

## Mes propositions d’amélioration

Envoyez chaque prompt séparément, après avoir vérifié que la version précédente fonctionne.

**1. Modèles d’impression**

```
Ajoute des modèles : 30, 50 ou 80 tickets par page, et un format rouleau thermique 58 mm (ESC/POS Bluetooth). Permets d’ajouter un logo, un numéro de contact, des instructions de connexion et une couleur par durée.
```

**2. QR code**

```
Ajoute un QR code facultatif sur chaque ticket, généré hors ligne, pointant vers l’adresse de connexion du hotspot que je saisis, avec le code prérempli. Vérifie la lisibilité à la taille choisie.
```

**3. Ventes et caisse**

```
Permets de marquer un ticket ou une plage comme vendu, avec vendeur et date. Ajoute un tableau de bord : stock restant par Wi-Fi et durée, recettes par jour et par mois, alerte de stock faible, export CSV.
```

**4. Sécurité**

```
Ajoute un verrouillage par code PIN ou empreinte, masque les codes dans les listes et chiffre les sauvegardes avec un mot de passe.
```

**5. Liaison directe avec MikroTik (plus tard)**

```
Ajoute un module facultatif qui se connecte en réseau local à l’API RouterOS pour importer les utilisateurs hotspot et repérer les codes déjà utilisés. Lecture seule, sans modifier le routeur.
```

## Vérifications avant de vendre des tickets

- Comparez le premier et le dernier code de chaque page avec Mikhmon.
- Imprimez une page à 100 % et contrôlez la découpe et la lisibilité.
- Testez la sauvegarde puis la restauration : sans elle, désinstaller l’application efface vos archives.

## Version 2 : correction, professionnalisation et APK

Ce prompt remplace le prompt de correction précédent. Collez-le en entier dans le même projet AI Studio.

```
Tu travailles sur le projet Android existant « Ticket » (Kotlin, Compose, Room). Corrige-le, améliore-le et professionnalise-le. Garde les fonctions existantes, l’applicationId, la clé de signature actuelle et toutes les données des utilisateurs. L’application reste en français et 100 % hors ligne, sans permission INTERNET.

LIVRAISON OBLIGATOIRE : APK DANS LE PROJET
- Compile toi-même l’APK dans ton environnement AI Studio. Ne me demande pas d’utiliser GitHub Actions, Android Studio ou un autre service.
- Exécute les tests, compile, puis copie l’APK dans le dossier apk/ du projet sous le nom Ticket-AESOLTEC-v2.0.apk (versionName 2.0, versionCode supérieur à l’actuel).
- Donne le chemin, la taille, la date et l’empreinte SHA-256 du fichier.
- Ne présente jamais un ancien APK comme nouveau. Si la compilation ou la copie échoue, dis-le clairement, montre l’erreur et corrige-la.
- Ne publie aucune clé ni mot de passe dans le dépôt.

CORRECTIONS (un test pour chacune)
1. Import : un lot distinct par combinaison Wi-Fi, durée, prix et devise, montré dans l’aperçu.
2. Restauration : refuser tout JSON sans app="Ticket", version, wifis, lots et tickets, ou avec des références incohérentes ; sauvegarder la base avant remplacement.
3. N’enregistrer une impression que si le PrintJob n’est ni annulé ni en échec.
4. « Imprimer » exclut les tickets vendus et annulés, et marque DUPLICATA les réimpressions si l’option est active.
5. La réimpression exclut les tickets annulés par défaut et ne change jamais leur statut.
6. Lot et tickets enregistrés dans une transaction Room ; si le PDF échoue, proposer de le régénérer sans réimporter.
7. PDF : désactiver les ligatures (fontFeatureSettings = "'liga' off, 'clig' off") et intégrer une police libre à chasse fixe distinguant 0/O et 1/l/I. Le texte extrait doit être identique pour rgzff3d et re7fhff.
8. Supprimer fallbackToDestructiveMigration et écrire les migrations Room ; tester la mise à jour depuis la version 1.
9. Recherche : paginer au lieu de couper à 500 résultats sans prévenir.
10. Corbeille : restaurer un dossier ne doit pas restaurer les lots supprimés séparément avant lui.

AMÉLIORATIONS
- Tableau de bord : stock par Wi-Fi et durée, ventes et recettes par jour et par mois, alerte de stock faible, export CSV.
- Vente rapide : marquer un ticket ou une plage comme vendu, avec vendeur et date.
- Personnalisation par Wi-Fi : logo, contact, instructions de connexion, QR code hors ligne facultatif.
- Verrouillage facultatif par PIN ou empreinte ; rappel de sauvegarde.
- Design professionnel cohérent : icône, écran de démarrage, thèmes clair et sombre, accessibilité.

IDENTITÉ (à reprendre exactement)
AESOLTEC AFRIQUE, Ouagadougou, Burkina Faso
Téléphones : +226 54 94 78 78 et +226 78 01 05 90
E-mail : aestechno.info@gmail.com
Spécialités : NTIC, électricité, électronique, informatique, réseaux et télécoms, Wi-Fi zone / hotspot, caméras de surveillance et de sécurité.

PAGES DANS L’APPLICATION (menu « Plus »)
- À propos : l’application, sa version, l’entreprise.
- Nos services : une carte par spécialité, avec bouton « Demander un devis » (message prérempli).
- Contact : appeler, SMS, WhatsApp, e-mail, partager la fiche de l’entreprise. Utiliser les applications du téléphone et gérer leur absence.
- Aide : guide illustré (import, impression à 100 %, réimpression, sauvegarde, restauration), FAQ et dépannage.
- Contrat de licence et conditions d’utilisation : objet, droits d’usage, propriété, responsabilités de l’utilisateur, limites, assistance, résiliation, litiges. Acceptation au premier lancement, sans jamais bloquer l’accès aux données existantes en cas de mise à jour.
- Charte d’utilisation et de confidentialité : données stockées localement, protection des codes, sauvegardes, usage loyal des tickets, engagements d’AESOLTEC AFRIQUE.

PROMOTION
Signature « Développé par AESOLTEC AFRIQUE » sur l’écran de démarrage et la page À propos. En marge des PDF, une ligne discrète avec le nom et un téléphone, désactivable dans les réglages. Aucune publicité sur les tickets ni fenêtre intrusive.

DOCUMENTS DU PROJET
README.md (présentation, captures réelles seulement, installation, utilisation, compilation, contact), AIDE.md, A_PROPOS.md, CONTACT.md, CONTRAT.md, CHARTE.md, CHANGELOG.md.
N’invente ni référence légale, ni certification, ni client, ni témoignage, ni numéro d’immatriculation. Indique en tête du contrat et de la charte qu’ils sont à faire valider par un juriste au Burkina Faso.

MÉTHODE
Travaille par étapes : corrections, puis pages et documents, puis améliorations. Compile après chaque étape et continue sans attendre. Termine par la liste des fichiers modifiés, les résultats réels des tests, ce qui n’est pas terminé et le chemin de l’APK.
```
