# Commandes du jour — app Android

**Auteur : Hervé D.** Compagnon Android du module PrestaShop
[commandesdujour-prestashop](https://github.com/gringo1er-rgb/commandesdujour-prestashop).

- Commandes et clients du jour (sélecteur de date, tiré-pour-raîchir)
- Barre du haut : total TTC réellement payé — jour et mois consultés
- Fiche commande : produits, totaux, coordonnées (appel/e-mail directs), changement de statut avec e-mail client optionnel
- Recherche globale (référence, nom, e-mail, téléphone)
- Android 8.0+ (minSdk 26). Les APK signées sont dans les [releases](../../releases).

## Build
`gradle assembleRelease` avec `ANDROID_HOME`, et pour signer :
`CDJ_SIGNING_FILE` / `CDJ_SIGNING_PASSWORD` (keystore hors du dépôt).
