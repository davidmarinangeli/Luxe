#!/usr/bin/env python3
"""The words of the Google Play page: `python3 tools/play/texts.py <ios/store/texts.json> <out folder>` (docs/play-store.md).

The long description is the App Store's (ios/store/texts.py), so there is one text to keep true: what differs on Android is changed here,
and the script stops when a sentence it has to change is no longer there. Play's title (30) and short description (80) are its own.
"""
import json, pathlib, sys

# Waits for the owner's choice of a name, the same one as on the App Store.
TITLE = {
    "en": "Luxe: Espresso Guide & Timer",
    "it": "Luxe: guida espresso e timer",
    "de": "Luxe: Espresso-Guide & Timer",
    "fr": "Luxe : guide espresso & chrono",
    "es": "Luxe: guía de espresso",
    "pt": "Luxe: guia de espresso",
    "cs": "Luxe: průvodce espressem",
    "sv": "Luxe: espressoguide och timer",
}
SHORT = {
    "en": "Every step of your drink, a timer that hears the pump, one thing to change.",
    "it": "Ogni passo della tua bevanda, un timer che sente la pompa, un solo consiglio.",
    "de": "Jeder Schritt zum Getränk, ein Timer, der die Pumpe hört, und ein klarer Tipp.",
    "fr": "Ta boisson pas à pas, un chrono qui entend la pompe, un seul conseil.",
    "es": "Tu bebida paso a paso, un cronómetro que oye la bomba y un solo consejo.",
    "pt": "A tua bebida passo a passo, um cronómetro que ouve a bomba e um só conselho.",
    "cs": "Nápoj krok za krokem, stopky, které slyší čerpadlo, a jediná rada.",
    "sv": "Din dryck steg för steg, en timer som hör pumpen och ett enda råd.",
}
# Play's own codes for the languages.
PLAY = {"en": "en-GB", "it": "it-IT", "de": "de-DE", "fr": "fr-FR", "es": "es-ES", "pt": "pt-PT", "cs": "cs-CZ", "sv": "sv-SE"}
# (what the App Store text says, what is true on Android): the phone's name, no videos in this edition, and the scale the iPhone lacks.
CHANGE = {
    "en": [("on your iPhone", "on your phone"), ("apart from the videos and the barcode lookup", "apart from the barcode lookup"),
           ("• Eighteen", "• Weighing with a Bluetooth scale (some Huajun, Timemore and Bookoo models)\n• Eighteen")],
    "it": [("sul tuo iPhone", "sul tuo telefono"), ("tranne i video e la ricerca", "tranne la ricerca"),
           ("• Diciotto", "• Pesare con una bilancia Bluetooth (alcuni modelli Huajun, Timemore e Bookoo)\n• Diciotto")],
    "de": [("auf deinem iPhone", "auf deinem Handy"), ("bis auf Videos und Barcode-Suche", "bis auf die Barcode-Suche"),
           ("• Achtzehn", "• Wiegen mit einer Bluetooth-Waage (einige Modelle von Huajun, Timemore und Bookoo)\n• Achtzehn")],
    "fr": [("sur ton iPhone", "sur ton téléphone"), ("sauf les vidéos et la recherche", "sauf la recherche"),
           ("• Dix-huit", "• Pesée avec une balance Bluetooth (certains modèles Huajun, Timemore et Bookoo)\n• Dix-huit")],
    "es": [("en tu iPhone", "en tu teléfono"), ("salvo los vídeos y la búsqueda", "salvo la búsqueda"),
           ("• Dieciocho", "• Pesar con una báscula Bluetooth (algunos modelos de Huajun, Timemore y Bookoo)\n• Dieciocho")],
    "pt": [("no teu iPhone", "no teu telemóvel"), ("exceto os vídeos e a pesquisa", "exceto a pesquisa"),
           ("• Dezoito", "• Pesar com uma balança Bluetooth (alguns modelos Huajun, Timemore e Bookoo)\n• Dezoito")],
    "cs": [("v tvém iPhonu", "ve tvém telefonu"), ("kromě videí a hledání", "kromě hledání"),
           ("• Osmnáct", "• Vážení s Bluetooth váhou (některé modely Huajun, Timemore a Bookoo)\n• Osmnáct")],
    "sv": [("i din iPhone", "i din telefon"), ("utom filmerna och streckkodssökningen", "utom streckkodssökningen"),
           ("• Arton", "• Vägning med en Bluetooth-våg (vissa modeller från Huajun, Timemore och Bookoo)\n• Arton")],
}


def page(lang, description):
    for old, new in CHANGE[lang]:
        assert description.count(old) == 1, f"{lang}: {old!r} is there {description.count(old)} times, not once"
        description = description.replace(old, new)
    assert "iPhone" not in description, lang
    for text, most in ((TITLE[lang], 30), (SHORT[lang], 80), (description, 4000)):
        assert len(text) <= most, f"{lang}: {len(text)} characters, {most} at most: {text[:80]}"
    return {"title": TITLE[lang], "short": SHORT[lang], "full": description}


if __name__ == "__main__":
    texts, out = json.loads(pathlib.Path(sys.argv[1]).read_text()), pathlib.Path(sys.argv[2])
    for lang in TITLE:
        folder = out / lang
        folder.mkdir(parents=True, exist_ok=True)
        p = page(lang, texts[lang]["description"].strip())
        (folder / "words.txt").write_text(f"{PLAY[lang]}\n\nTITLE\n{p['title']}\n\nSHORT DESCRIPTION\n{p['short']}\n\nFULL DESCRIPTION\n{p['full']}\n")
        print(lang, len(p["title"]), len(p["short"]), len(p["full"]))
