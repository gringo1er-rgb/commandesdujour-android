# Commandes du jour — app Android

![Commandes du jour v2.0 — Cockpit Android pour PrestaShop 9](docs/banner-v2.0.0.png)

**Auteur : Hervé D.** Compagnon Android moderne (Jetpack Compose + Material 3) du module PrestaShop
[commandesdujour-prestashop](https://github.com/gringo1er-rgb/commandesdujour-prestashop).

## Nouveautés v2.4.0
- **Téléchargement & partage de facture PDF** : sur la fiche d'une commande disposant d'une facture (module PrestaShop v1.5.0+), télécharge le PDF officiel PrestaShop dans **Téléchargements**, l'ouvre directement dans votre lecteur PDF ou le partage (e-mail, WhatsApp, Drive…) en un toucher

## Nouveautés v2.3.0
- **Notifications de nouvelles commandes (100 % local via `WorkManager`)** : vérification périodique en arrière-plan (15 min, 30 min ou 1 h) sans serveur tiers ni compte Firebase, option **heures silencieuses (22h – 08h)**, bouton de notification de test, ouverture directe de la fiche commande (ou du cockpit du jour) au toucher, et mise à jour automatique du widget d'écran d'accueil

## Nouveautés v2.2.0
- **Connexion instantanée par QR code** : bouton **Scanner un QR code PrestaShop** dans l'écran de connexion/paramètres (caméra CameraX + décodeur ZXing 100 % hors ligne, lampe torche intégrée). Remplit automatiquement l'adresse et le token générés par le module PrestaShop v1.4.0+ et lance immédiatement le test de connexion

## Nouveautés v2.1.0
- **Widget d'écran d'accueil Android (4×2 redimensionnable)** : affiche en un coup d'œil le CA payé du jour, le CA payé du mois en cours, le nombre de commandes et de nouveaux clients du jour, avec un **bouton de rafraîchissement direct** et ouverture de l'application au toucher (synchronisation automatique avec l'app et toutes les 30 min)

## Nouveautés v2.0.0
- Interface entièrement refondue en **Jetpack Compose + Material 3** avec thème clair / sombre / système inspiré du logo bleu nuit & cyan
- **Cockpit KPI** en en-tête : CA payé du jour, CA payé du mois consulté, nombre de commandes et nouveaux clients
- **Navigation rapide par date** : boutons jour précédent / suivant, sélecteur de date Material 3, retour rapide à aujourd'hui
- **Filtres par statut** en un geste sur les commandes du jour et chargement fluide avec squelettes animés
- **Fiche commande complète** : changement de statut via feuille modale colorée (avec envoi d'e-mail optionnel), fiche client avec actions rapides (appel, SMS, e-mail), adresse de livraison + itinéraire Maps + copie en un clic, articles détaillés avec références et prix unitaires, récapitulatif TTC, note mise en avant et timeline visuelle de l'historique
- **Fiche client interactive** : feuille modale avec statistiques (commandes, total dépensé, newsletter) et actions rapides (appel, SMS, e-mail, copie)
- **Recherche globale instantanée** (debounce en direct, filtres Commandes / Clients)
- **Test de connexion complet** vérifiant à la fois l'accès à la boutique et la validité du token API
- Compatible **Android 8.0+ (minSdk 26)** avec migration transparente des préférences existantes (`base_url`, `token`, `shop_name`)

## Build
```bash
./gradlew assembleDebug
```
Pour générer une APK release signée :
```bash
CDJ_SIGNING_FILE=/chemin/keystore.jks CDJ_SIGNING_PASSWORD=... ./gradlew assembleRelease
```
