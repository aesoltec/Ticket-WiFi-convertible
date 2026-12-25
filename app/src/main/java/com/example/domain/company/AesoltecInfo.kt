package com.example.domain.company

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

data class AesoltecSpecialty(
    val title: String,
    val description: String,
    val quoteSubject: String,
)

data class LegalSection(
    val heading: String,
    val body: String,
)

data class HelpFaqItem(
    val question: String,
    val answer: String,
)

object AesoltecInfo {
    const val COMPANY_NAME = "AESOLTEC AFRIQUE"
    const val LOCATION = "Ouagadougou, Burkina Faso"
    const val PHONE_PRIMARY = "+226 54 94 78 78"
    const val PHONE_PRIMARY_DIGITS = "22654947878"
    const val PHONE_SECONDARY = "+226 78 01 05 90"
    const val PHONE_SECONDARY_DIGITS = "22678010590"
    const val EMAIL = "aestechno.info@gmail.com"
    const val SIGNATURE = "Développé par AESOLTEC AFRIQUE"
    const val APP_NAME = "Ticket"
    const val APP_VERSION = "2.0"

    const val LEGAL_DRAFT_NOTICE =
        "Document à faire valider par un juriste au Burkina Faso avant toute diffusion commerciale définitive."

    val specialties: List<AesoltecSpecialty> = listOf(
        AesoltecSpecialty(
            title = "NTIC",
            description = "Solutions numériques, conseil technique et intégration d'outils informatiques et de communication adaptés aux activités locales.",
            quoteSubject = "Demande de devis — Services NTIC",
        ),
        AesoltecSpecialty(
            title = "Électricité",
            description = "Installations électriques, câblage, protection, tableaux électriques et dépannage pour habitations, bureaux et commerces.",
            quoteSubject = "Demande de devis — Électricité",
        ),
        AesoltecSpecialty(
            title = "Électronique",
            description = "Diagnostic, maintenance, réparation et montage d'équipements électroniques et d'alimentations.",
            quoteSubject = "Demande de devis — Électronique",
        ),
        AesoltecSpecialty(
            title = "Informatique",
            description = "Fourniture, configuration, maintenance matérielle et logicielle de postes de travail et d'équipements de gestion.",
            quoteSubject = "Demande de devis — Informatique",
        ),
        AesoltecSpecialty(
            title = "Réseaux et télécoms",
            description = "Conception, câblage structuré, configuration de routeurs, points d'accès et interconnexion de sites.",
            quoteSubject = "Demande de devis — Réseaux et télécoms",
        ),
        AesoltecSpecialty(
            title = "Wi-Fi zone / hotspot",
            description = "Déploiement de portails captifs, couverture Wi-Fi extérieure et intérieure, gestion de tickets prépayés et optimisation du signal.",
            quoteSubject = "Demande de devis — Wi-Fi zone / hotspot",
        ),
        AesoltecSpecialty(
            title = "Caméras de surveillance et de sécurité",
            description = "Étude, pose, configuration d'enregistreurs et maintenance de systèmes de vidéosurveillance pour sécuriser vos locaux.",
            quoteSubject = "Demande de devis — Caméras de surveillance et sécurité",
        ),
    )

    val shareCardText: String = buildString {
        appendLine(COMPANY_NAME)
        appendLine(LOCATION)
        appendLine("Tél. 1 : $PHONE_PRIMARY")
        appendLine("Tél. 2 : $PHONE_SECONDARY")
        appendLine("E-mail : $EMAIL")
        appendLine()
        appendLine("Spécialités : NTIC, électricité, électronique, informatique, réseaux et télécoms, Wi-Fi zone / hotspot, caméras de surveillance et de sécurité.")
    }

    val helpSteps: List<LegalSection> = listOf(
        LegalSection(
            heading = "1. Importer vos tickets",
            body = "Depuis l'accueil, appuyez sur « Nouveau lot ». Choisissez un fichier PDF, CSV ou TXT, ou collez directement votre texte. Si vos tickets comportent plusieurs noms de Wi-Fi, durées, prix ou devises, l'application crée automatiquement un lot distinct par combinaison et vous les affiche dans l'aperçu avant enregistrement.",
        ),
        LegalSection(
            heading = "2. Enregistrer et générer le PDF",
            body = "Chaque lot et ses tickets sont enregistrés dans une transaction locale sécurisée. Si la génération PDF est annulée ou échoue (par exemple manque d'espace), vos tickets restent conservés : vous pouvez régénérer le PDF à tout moment depuis la fiche du lot sans réimporter le fichier.",
        ),
        LegalSection(
            heading = "3. Imprimer à 100 %",
            body = "Les planches PDF sont calibrées en format A4 (30, 50 ou 80 tickets par page). Dans le dialogue d'impression, choisissez toujours « Taille réelle / 100 % » (sans ajuster à la page) afin de préserver les dimensions exactes de découpe et la netteté de la police à chasse fixe.",
        ),
        LegalSection(
            heading = "4. Impression principale et réimpression",
            body = "Le bouton « Imprimer » principal exclut automatiquement les tickets marqués Vendu et Annulé. Lors d'une réimpression, les tickets annulés sont exclus par défaut et leur statut n'est jamais modifié. Si l'option DUPLICATA est active, le filigrane apparaît sur la planche. Une impression n'est ajoutée à l'historique que si la tâche d'impression n'est ni annulée ni en échec.",
        ),
        LegalSection(
            heading = "5. Sauvegarde et restauration",
            body = "L'application fonctionne 100 % hors ligne. Désinstaller l'application efface les données locales. Pensez à exporter régulièrement une sauvegarde JSON depuis Réglages (et des fichiers CSV pour vos analyses). Avant toute restauration, le JSON est strictement vérifié et une sauvegarde interne de sécurité est créée automatiquement.",
        ),
        LegalSection(
            heading = "6. Corbeille et récupération",
            body = "Les dossiers Wi-Fi et les lots supprimés vont dans la Corbeille pendant 30 jours. Restaurer un dossier Wi-Fi ne restaure jamais un lot qui avait été placé à la corbeille séparément avant le dossier.",
        ),
    )

    val helpFaqs: List<HelpFaqItem> = listOf(
        HelpFaqItem(
            question = "Les caractères 0/O et 1/l/I sont-ils bien distingués ?",
            answer = "Oui. Les codes sont rendus avec la police libre à chasse fixe JetBrains Mono intégrée à l'application et avec les ligatures désactivées ('liga' off, 'clig' off, 'calt' off).",
        ),
        HelpFaqItem(
            question = "L'application nécessite-t-elle Internet ?",
            answer = "Non. Ticket v2.0 n'a aucune permission INTERNET. Toutes vos données et vos PDF restent exclusivement sur votre téléphone.",
        ),
        HelpFaqItem(
            question = "Comment éviter de perdre mes données en cas de changement de téléphone ?",
            answer = "Ouvrez Réglages → Exporter une sauvegarde JSON et conservez le fichier sur une carte SD, un ordinateur ou votre espace personnel de stockage.",
        ),
        HelpFaqItem(
            question = "Que faire si un fichier JSON de sauvegarde est refusé ?",
            answer = "La restauration refuse tout fichier sans les champs obligatoires (app=\"Ticket\", version, wifis, lots, tickets) ou contenant des références cassées afin de protéger votre base actuelle.",
        ),
        HelpFaqItem(
            question = "Comment personnaliser mes tickets avec un logo ou un numéro ?",
            answer = "Ouvrez un dossier Wi-Fi puis appuyez sur « Personnaliser ». Vous pouvez ajouter un logo local, un numéro de contact, des consignes de connexion et l'adresse du portail hotspot.",
        ),
        HelpFaqItem(
            question = "J'ai oublié mon code PIN local, que faire ?",
            answer = "Le code PIN est stocké uniquement sous forme de hachage salé SHA-256 sur l'appareil (aucun serveur distant). Notez-le précieusement. Pour le réinitialiser sans perte de vos données, contactez le support AESOLTEC AFRIQUE muni de votre sauvegarde JSON.",
        ),
    )

    val contractSections: List<LegalSection> = listOf(
        LegalSection(
            heading = "1. Objet",
            body = "Le présent contrat encadre l'utilisation de l'application mobile « Ticket » (version 2.0), développée par AESOLTEC AFRIQUE (Ouagadougou, Burkina Faso), dédiée à l'importation, l'archivage local, la génération PDF, l'impression et le suivi hors ligne de tickets Wi-Fi.",
        ),
        LegalSection(
            heading = "2. Droits d'usage",
            body = "L'utilisateur bénéficie d'un droit d'utilisation non exclusif, personnel ou professionnel, sur ses appareils Android compatibles. L'utilisateur demeure seul propriétaire des fichiers importés, des codes tickets, des historiques et des sauvegardes créés dans l'application.",
        ),
        LegalSection(
            heading = "3. Propriété intellectuelle",
            body = "Le nom de l'application dans le cadre du présent service, la marque AESOLTEC AFRIQUE, les éléments graphiques propres à l'interface et le code source développé par AESOLTEC AFRIQUE restent la propriété de leurs auteurs respectifs. Les bibliothèques libres intégrées (dont la police JetBrains Mono) demeurent soumises à leurs licences propres.",
        ),
        LegalSection(
            heading = "4. Responsabilités de l'utilisateur",
            body = "L'utilisateur est responsable de l'exactitude des fichiers de tickets importés, du contrôle visuel avant impression, de la confidentialité de ses codes d'accès et de la réalisation régulière de sauvegardes externes JSON.",
        ),
        LegalSection(
            heading = "5. Limites de responsabilité",
            body = "L'application fonctionne hors ligne et ne transmet aucune donnée à AESOLTEC AFRIQUE. En conséquence, AESOLTEC AFRIQUE ne peut être tenue responsable de la perte de données résultant d'une désinstallation, d'une panne, d'un vol de téléphone ou de l'absence de sauvegarde externe, ni des litiges entre l'exploitant du hotspot et ses clients finaux.",
        ),
        LegalSection(
            heading = "6. Assistance",
            body = "Pour toute question technique, demande d'amélioration ou demande de devis, vous pouvez contacter AESOLTEC AFRIQUE à Ouagadougou aux numéros $PHONE_PRIMARY / $PHONE_SECONDARY ou par e-mail à $EMAIL.",
        ),
        LegalSection(
            heading = "7. Résiliation",
            body = "L'utilisateur peut cesser d'utiliser l'application à tout moment en la désinstallant, après avoir exporté ses sauvegardes s'il souhaite conserver ses archives. En cas de non-respect manifeste des droits d'usage, le droit d'utilisation peut être révoqué.",
        ),
        LegalSection(
            heading = "8. Droit applicable et litiges",
            body = "À défaut de résolution amiable avec AESOLTEC AFRIQUE, tout différend sera soumis aux règles de droit et juridictions compétentes du Burkina Faso, sous réserve de validation finale du présent texte par un juriste au Burkina Faso.",
        ),
    )

    val charterSections: List<LegalSection> = listOf(
        LegalSection(
            heading = "1. Données strictement locales",
            body = "Ticket v2.0 ne comporte ni compte utilisateur, ni publicité intrusive, ni serveur distant, ni permission Internet. Vos dossiers Wi-Fi, lots, codes tickets, historiques d'impression, ventes rapides, réglages et logos choisis sont stockés exclusivement sur votre appareil.",
        ),
        LegalSection(
            heading = "2. Protection des codes tickets",
            body = "Un code ticket représente un accès payant. Ne partagez pas vos sauvegardes JSON ni vos exports CSV sur des canaux non sécurisés. Activez le verrouillage par code PIN optionnel dans Réglages si plusieurs personnes accèdent au téléphone.",
        ),
        LegalSection(
            heading = "3. Politique de sauvegarde",
            body = "Avant chaque restauration, l'application crée automatiquement une sauvegarde interne de sécurité dans le stockage privé de l'application. Exportez régulièrement une copie JSON externe hors du téléphone pour prévenir toute perte matérielle.",
        ),
        LegalSection(
            heading = "4. Usage loyal et légal",
            body = "L'utilisateur s'engage à utiliser l'application uniquement pour des réseaux Wi-Fi qu'il est autorisé à exploiter et à respecter la réglementation applicable aux services de communications et de commerce au Burkina Faso.",
        ),
        LegalSection(
            heading = "5. Engagements d'AESOLTEC AFRIQUE",
            body = "AESOLTEC AFRIQUE s'engage à ne collecter aucune donnée personnelle depuis l'application hors ligne, à maintenir la transparence sur les limites techniques connues et à rester disponible via ses coordonnées officielles pour le support.",
        ),
        LegalSection(
            heading = "6. Validation juridique",
            body = "Ce document constitue une base opérationnelle rédigée pour l'application Ticket v2.0. Il doit être relu et validé par un juriste au Burkina Faso avant toute utilisation contractuelle formelle.",
        ),
    )

    fun dialPhone(context: Context, phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.replace(" ", "")}"))
        launchSafely(context, intent, "Aucune application téléphone disponible.")
    }

    fun sendSms(context: Context, phone: String, message: String = "Bonjour AESOLTEC AFRIQUE, ") {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phone.replace(" ", "")}")).apply {
            putExtra("sms_body", message)
        }
        launchSafely(context, intent, "Aucune application SMS disponible.")
    }

    fun openWhatsApp(context: Context, phoneDigits: String, message: String = "Bonjour AESOLTEC AFRIQUE, ") {
        val encoded = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$phoneDigits?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        launchSafely(context, intent, "WhatsApp ou navigateur introuvable sur cet appareil.")
    }

    fun sendEmail(
        context: Context,
        subject: String = "Contact depuis l'application Ticket v2.0",
        body: String = "Bonjour AESOLTEC AFRIQUE,\n\n",
    ) {
        val uri = Uri.parse("mailto:$EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri)
        launchSafely(context, intent, "Aucune application e-mail disponible.")
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launchSafely(context, Intent.createChooser(intent, title), "Impossible d'ouvrir le partage.")
    }

    private fun launchSafely(context: Context, intent: Intent, fallbackMessage: String) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_LONG).show()
        }
    }
}
