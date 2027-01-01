#!/usr/bin/env python3
"""The App Store words, in the app's eight languages. `python3 ios/store/texts.py` checks Apple's lengths and writes
texts.json (read by web/scripts/store-frames.mjs). Keywords never name Ninja or another app (guideline 2.3.7)."""
import json, pathlib
L = {}
def add(lang, apple, subtitle, promo, keywords, description, captions):
    L[lang] = dict(apple=apple, subtitle=subtitle, promo=promo, keywords=keywords, description=description.strip(), captions=captions)

add('en', 'en-GB', 'Guide and timer for espresso',
 'Pick a drink and follow along: the right setting at each step, a timer that hears the pump, and one thing to change if it tasted off.',
 'coffee,barista,latte,cappuccino,grind,dial in,shot,beans,recipes,cold brew,flat white,milk,descale', '''
Luxe walks you through every drink on a Ninja Luxe Café, times the shot and tells you the one thing to change next time.

ONE GUIDE, FROM BASKET TO TASTE
Each step shows the part to touch and the setting for your coffee: basket, grind, tamp, lock, brew, milk.

A TIMER THAT LISTENS
Allow the microphone and the timer follows the machine's pump. The guide moves on by itself when the grinder or the frother is done. The sound is worked out on your iPhone and never sent. You can always tap instead.

ONE CHANGE AT A TIME
Say if the shot was sour, balanced or bitter. The coach looks at your time, your weight and your last shots, and suggests a single change.

UP TO 66 DRINKS
Espresso, americano, filter, cold-pressed, milk and iced drinks, with 42 recipes. Tick what you have in your kitchen and see what you can make, or build a drink of your own.

EVERY COFFEE KEEPS ITS SETTINGS
Grind, temperature and roast date stay with the bag. Photograph the barcode and Luxe can look the coffee up.

AND ALSO
• Cleaning, descaling, and what that light means
• Eighteen cups to pour into
• A short menu for your guests
• Works offline, apart from the videos and the barcode lookup

Free, with no account and no ads.

For the models ES301, ES351, ES352, ES501, ES601 and ES701. Luxe doesn't connect to the machine: it listens, or you enter the values.

Luxe is an independent app. SharkNinja did not make it, check it or approve it. Ninja and Ninja Luxe are trademarks of their owner.''',
 dict(home='Pick a drink. Luxe walks you through it.', shot='It hears the pump and times your shot.', coach='Say how it tasted. Change one thing.', grind='The right setting at every step.', kitchen='Drinks from what you have at home.', beans='Every coffee keeps its own grind.', cup='Served in your favourite cup.'))

add('it', 'it', 'Guida e timer per l’espresso',
 'Scegli cosa bere e segui i passi: la regolazione giusta ogni volta, un timer che sente la pompa e una sola cosa da cambiare se il gusto non va.',
 'caffè,barista,latte,cappuccino,macinatura,chicchi,ricette,cold brew,flat white,schiuma,decalcificare', '''
Luxe ti accompagna in ogni bevanda con una Ninja Luxe Café, cronometra il caffè e ti dice l’unica cosa da cambiare la prossima volta.

UNA SOLA GUIDA, DAL FILTRO AL GUSTO
Ogni passo mostra cosa toccare e la regolazione per il tuo caffè: filtro, macinatura, pressatura, aggancio, erogazione, latte.

UN TIMER CHE ASCOLTA
Consenti il microfono e il timer segue la pompa della macchina. La guida va avanti da sola quando il macinino o il montalatte ha finito. Il suono viene analizzato sul tuo iPhone e non viene mai inviato. Se preferisci, puoi sempre toccare.

UN CAMBIAMENTO ALLA VOLTA
Di’ se il caffè era acido, equilibrato o amaro. Il coach guarda il tempo, il peso e i tuoi ultimi caffè, e propone una sola modifica.

FINO A 66 BEVANDE
Espresso, americano, filtro, cold-pressed, bevande con latte e fredde, con 42 ricette. Spunta quello che hai in cucina e scopri cosa puoi preparare, oppure crea una bevanda tua.

OGNI CAFFÈ TIENE LE SUE REGOLAZIONI
Macinatura, temperatura e data di tostatura restano con il sacchetto. Fotografa il codice a barre e Luxe può cercare il caffè.

E POI
• Pulizia, decalcificazione e cosa vuol dire quella spia
• Diciotto tazze in cui versare
• Un menu breve per i tuoi ospiti
• Funziona offline, tranne i video e la ricerca del codice a barre

Gratis, senza account e senza pubblicità.

Per i modelli ES301, ES351, ES352, ES501, ES601 ed ES701. Luxe non si collega alla macchina: ascolta, oppure inserisci tu i valori.

Luxe è un’app indipendente. SharkNinja non l’ha realizzata, verificata né approvata. Ninja e Ninja Luxe sono marchi del rispettivo proprietario.''',
 dict(home='Scegli cosa bere. Luxe ti guida.', shot='Sente la pompa e cronometra il caffè.', coach='Di’ com’era. Cambia una cosa sola.', grind='La regolazione giusta a ogni passo.', kitchen='Bevande con quello che hai in casa.', beans='Ogni caffè tiene la sua macinatura.', cup='Nella tua tazza preferita.'))

add('de', 'de-DE', 'Anleitung & Timer für Espresso',
 'Wähle ein Getränk und folge den Schritten: die richtige Einstellung, ein Timer, der die Pumpe hört, und eine einzige Änderung, wenn es nicht schmeckt.',
 'kaffee,barista,latte,cappuccino,mahlgrad,bohnen,rezepte,cold brew,flat white,milch,entkalken', '''
Luxe führt dich durch jedes Getränk an einer Ninja Luxe Café, stoppt die Zeit und sagt dir, was du beim nächsten Mal ändern solltest.

EINE ANLEITUNG, VOM SIEB BIS ZUM GESCHMACK
Jeder Schritt zeigt, was du anfasst, und die Einstellung für deinen Kaffee: Sieb, Mahlgrad, Tampen, Einspannen, Brühen, Milch.

EIN TIMER, DER ZUHÖRT
Erlaube das Mikrofon, und der Timer folgt der Pumpe der Maschine. Die Anleitung geht von selbst weiter, wenn Mahlwerk oder Milchschäumer fertig sind. Der Ton wird auf deinem iPhone ausgewertet und nie gesendet. Tippen geht immer auch.

EINE ÄNDERUNG NACH DER ANDEREN
Sag, ob der Shot sauer, ausgewogen oder bitter war. Der Coach sieht sich Zeit, Gewicht und deine letzten Shots an und schlägt genau eine Änderung vor.

BIS ZU 66 GETRÄNKE
Espresso, Americano, Filterkaffee, Cold-Pressed, Milchgetränke und Eiskaffee, dazu 42 Rezepte. Hake ab, was du in der Küche hast, und sieh, was du daraus machen kannst, oder stell dir ein eigenes Getränk zusammen.

JEDER KAFFEE BEHÄLT SEINE EINSTELLUNGEN
Mahlgrad, Temperatur und Röstdatum bleiben beim Beutel. Fotografiere den Barcode, und Luxe kann den Kaffee nachschlagen.

AUSSERDEM
• Reinigen, Entkalken und was das Lämpchen bedeutet
• Achtzehn Tassen zum Einschenken
• Eine kurze Karte für deine Gäste
• Funktioniert offline, bis auf Videos und Barcode-Suche

Kostenlos, ohne Konto und ohne Werbung.

Für die Modelle ES301, ES351, ES352, ES501, ES601 und ES701. Luxe verbindet sich nicht mit der Maschine: Es hört zu, oder du gibst die Werte ein.

Luxe ist eine unabhängige App. SharkNinja hat sie weder entwickelt noch geprüft noch freigegeben. Ninja und Ninja Luxe sind Marken ihres Inhabers.''',
 dict(home='Getränk wählen. Luxe führt dich durch.', shot='Hört die Pumpe und stoppt die Zeit.', coach='Sag, wie es war. Ändere eine Sache.', grind='Bei jedem Schritt richtig eingestellt.', kitchen='Getränke aus dem, was du da hast.', beans='Jeder Kaffee behält seinen Mahlgrad.', cup='In deiner Lieblingstasse.'))

add('fr', 'fr-FR', 'Guide et chrono pour espresso',
 'Choisis une boisson et suis les étapes : le bon réglage, un chrono qui entend la pompe, et une seule chose à changer si le goût n’y est pas.',
 'café,barista,latte,cappuccino,mouture,grains,recettes,cold brew,flat white,lait,mousse,détartrage', '''
Luxe t’accompagne pour chaque boisson sur une Ninja Luxe Café, chronomètre l’extraction et te dit la seule chose à changer la prochaine fois.

UN SEUL GUIDE, DU PANIER AU GOÛT
Chaque étape montre ce qu’il faut toucher et le réglage pour ton café : panier, mouture, tassage, verrouillage, extraction, lait.

UN CHRONO QUI ÉCOUTE
Autorise le micro et le chrono suit la pompe de la machine. Le guide avance tout seul quand le moulin ou le mousseur a fini. Le son est analysé sur ton iPhone et n’est jamais envoyé. Tu peux toujours toucher l’écran à la place.

UN CHANGEMENT À LA FOIS
Dis si le café était acide, équilibré ou amer. Le coach regarde ton temps, ton poids et tes derniers cafés, et propose un seul changement.

JUSQU’À 66 BOISSONS
Espresso, americano, filtre, cold-pressed, boissons lactées et glacées, avec 42 recettes. Coche ce que tu as dans ta cuisine et vois ce que tu peux préparer, ou crée ta propre boisson.

CHAQUE CAFÉ GARDE SES RÉGLAGES
Mouture, température et date de torréfaction restent avec le paquet. Photographie le code-barres et Luxe peut chercher le café.

ET AUSSI
• Nettoyage, détartrage, et ce que veut dire ce voyant
• Dix-huit tasses où verser
• Un petit menu pour tes invités
• Fonctionne hors ligne, sauf les vidéos et la recherche du code-barres

Gratuit, sans compte et sans publicité.

Pour les modèles ES301, ES351, ES352, ES501, ES601 et ES701. Luxe ne se connecte pas à la machine : il écoute, ou tu saisis les valeurs.

Luxe est une app indépendante. SharkNinja ne l’a ni créée, ni vérifiée, ni approuvée. Ninja et Ninja Luxe sont des marques de leur propriétaire.''',
 dict(home='Choisis ta boisson. Luxe te guide.', shot='Il entend la pompe et chronomètre.', coach='Dis le goût. Change une seule chose.', grind='Le bon réglage à chaque étape.', kitchen='Des boissons avec ce que tu as.', beans='Chaque café garde sa mouture.', cup='Dans ta tasse préférée.'))

add('es', 'es-ES', 'Guía y cronómetro de espresso',
 'Elige una bebida y sigue los pasos: el ajuste correcto, un cronómetro que oye la bomba y una sola cosa que cambiar si el sabor no convence.',
 'café,barista,latte,cappuccino,molienda,granos,recetas,cold brew,flat white,leche,descalcificar', '''
Luxe te acompaña en cada bebida con una Ninja Luxe Café, cronometra el café y te dice lo único que debes cambiar la próxima vez.

UNA SOLA GUÍA, DEL FILTRO AL SABOR
Cada paso muestra qué tocar y el ajuste para tu café: filtro, molienda, prensado, encaje, extracción, leche.

UN CRONÓMETRO QUE ESCUCHA
Permite el micrófono y el cronómetro seguirá la bomba de la máquina. La guía avanza sola cuando el molinillo o el espumador termina. El sonido se analiza en tu iPhone y nunca se envía. Siempre puedes tocar la pantalla si lo prefieres.

UN CAMBIO CADA VEZ
Di si el café estaba ácido, equilibrado o amargo. El coach mira tu tiempo, tu peso y tus últimos cafés, y propone un único cambio.

HASTA 66 BEBIDAS
Espresso, americano, filtro, cold-pressed, bebidas con leche y con hielo, con 42 recetas. Marca lo que tienes en la cocina y mira qué puedes preparar, o crea tu propia bebida.

CADA CAFÉ GUARDA SUS AJUSTES
Molienda, temperatura y fecha de tueste se quedan con la bolsa. Haz una foto del código de barras y Luxe puede buscar el café.

Y ADEMÁS
• Limpieza, descalcificación y qué significa esa luz
• Dieciocho tazas donde servirlo
• Un menú breve para tus invitados
• Funciona sin conexión, salvo los vídeos y la búsqueda del código de barras

Gratis, sin cuenta y sin anuncios.

Para los modelos ES301, ES351, ES352, ES501, ES601 y ES701. Luxe no se conecta a la máquina: escucha, o introduces tú los valores.

Luxe es una app independiente. SharkNinja no la ha creado, revisado ni aprobado. Ninja y Ninja Luxe son marcas de su propietario.''',
 dict(home='Elige una bebida. Luxe te guía.', shot='Oye la bomba y cronometra tu café.', coach='Di cómo sabía. Cambia una sola cosa.', grind='El ajuste correcto en cada paso.', kitchen='Bebidas con lo que tienes en casa.', beans='Cada café guarda su molienda.', cup='En tu taza favorita.'))

add('pt', 'pt-PT', 'Guia e cronómetro de espresso',
 'Escolhe uma bebida e segue os passos: a regulação certa, um cronómetro que ouve a bomba e uma só coisa a mudar se o sabor não agradar.',
 'café,barista,latte,cappuccino,moagem,grãos,receitas,cold brew,flat white,leite,espuma,descalcificar', '''
O Luxe acompanha-te em cada bebida com uma Ninja Luxe Café, cronometra o café e diz-te a única coisa a mudar da próxima vez.

UM SÓ GUIA, DO FILTRO AO SABOR
Cada passo mostra onde tocar e a regulação para o teu café: filtro, moagem, prensagem, encaixe, extração, leite.

UM CRONÓMETRO QUE OUVE
Permite o microfone e o cronómetro segue a bomba da máquina. O guia avança sozinho quando o moinho ou o espumador termina. O som é analisado no teu iPhone e nunca é enviado. Podes sempre tocar no ecrã, se preferires.

UMA MUDANÇA DE CADA VEZ
Diz se o café estava ácido, equilibrado ou amargo. O coach olha para o tempo, o peso e os teus últimos cafés, e sugere uma única mudança.

ATÉ 66 BEBIDAS
Espresso, americano, filtro, cold-pressed, bebidas com leite e com gelo, com 42 receitas. Assinala o que tens na cozinha e vê o que podes preparar, ou cria uma bebida tua.

CADA CAFÉ GUARDA AS SUAS REGULAÇÕES
Moagem, temperatura e data de torra ficam com o saco. Fotografa o código de barras e o Luxe pode procurar o café.

E AINDA
• Limpeza, descalcificação e o que significa aquela luz
• Dezoito chávenas onde servir
• Um pequeno menu para os teus convidados
• Funciona sem ligação, exceto os vídeos e a pesquisa do código de barras

Grátis, sem conta e sem anúncios.

Para os modelos ES301, ES351, ES352, ES501, ES601 e ES701. O Luxe não se liga à máquina: ouve, ou és tu a introduzir os valores.

O Luxe é uma app independente. A SharkNinja não a criou, verificou nem aprovou. Ninja e Ninja Luxe são marcas do respetivo proprietário.''',
 dict(home='Escolhe uma bebida. O Luxe guia-te.', shot='Ouve a bomba e cronometra o café.', coach='Diz como sabia. Muda uma só coisa.', grind='A regulação certa em cada passo.', kitchen='Bebidas com o que tens em casa.', beans='Cada café guarda a sua moagem.', cup='Na tua chávena preferida.'))

add('cs', 'cs', 'Průvodce a stopky na espresso',
 'Vyber si nápoj a postupuj krok za krokem: správné nastavení, stopky, které slyší čerpadlo, a jediná věc ke změně, když chuť nesedí.',
 'káva,barista,latte,cappuccino,mletí,zrna,recepty,cold brew,flat white,mléko,pěna,odvápnění', '''
Luxe tě provede každým nápojem na Ninja Luxe Café, změří čas a řekne ti jedinou věc, kterou příště změnit.

JEDEN PRŮVODCE, OD SÍTKA PO CHUŤ
Každý krok ukazuje, čeho se dotknout, a nastavení pro tvou kávu: sítko, mletí, pěchování, nasazení, extrakce, mléko.

STOPKY, KTERÉ POSLOUCHAJÍ
Povol mikrofon a stopky se řídí čerpadlem stroje. Průvodce jde dál sám, když mlýnek nebo napěňovač skončí. Zvuk se zpracuje v tvém iPhonu a nikam se neposílá. Vždycky můžeš místo toho klepnout.

JEDNA ZMĚNA PO DRUHÉ
Řekni, jestli bylo espresso kyselé, vyvážené, nebo hořké. Trenér se podívá na čas, váhu a poslední kávy a navrhne jedinou změnu.

AŽ 66 NÁPOJŮ
Espresso, americano, filtrovaná káva, cold-pressed, mléčné a ledové nápoje a 42 receptů. Zaškrtni, co máš v kuchyni, a uvidíš, co z toho připravíš, nebo si sestav vlastní nápoj.

KAŽDÁ KÁVA SI PAMATUJE NASTAVENÍ
Mletí, teplota a datum pražení zůstávají u sáčku. Vyfoť čárový kód a Luxe může kávu vyhledat.

A TAKÉ
• Čištění, odvápnění a co znamená ta kontrolka
• Osmnáct šálků, do kterých nalít
• Krátké menu pro tvé hosty
• Funguje offline, kromě videí a hledání čárového kódu

Zdarma, bez účtu a bez reklam.

Pro modely ES301, ES351, ES352, ES501, ES601 a ES701. Luxe se ke stroji nepřipojuje: poslouchá, nebo hodnoty zadáš.

Luxe je nezávislá aplikace. SharkNinja ji nevytvořil, neověřil ani neschválil. Ninja a Ninja Luxe jsou ochranné známky svého vlastníka.''',
 dict(home='Vyber nápoj. Luxe tě provede.', shot='Slyší čerpadlo a měří čas.', coach='Řekni, jak chutnalo. Změň jednu věc.', grind='Správné nastavení v každém kroku.', kitchen='Nápoje z toho, co máš doma.', beans='Každá káva má své mletí.', cup='Ve tvém oblíbeném šálku.'))

add('sv', 'sv', 'Guide och timer för espresso',
 'Välj en dryck och följ stegen: rätt inställning, en timer som hör pumpen och en enda sak att ändra om smaken inte sitter.',
 'kaffe,barista,latte,cappuccino,malning,bönor,recept,cold brew,flat white,mjölk,skum,avkalkning', '''
Luxe guidar dig genom varje dryck på en Ninja Luxe Café, tar tiden och säger vad du ska ändra nästa gång.

EN GUIDE, FRÅN SIL TILL SMAK
Varje steg visar vad du ska röra och inställningen för ditt kaffe: sil, malning, packning, låsning, bryggning, mjölk.

EN TIMER SOM LYSSNAR
Tillåt mikrofonen så följer timern maskinens pump. Guiden går vidare av sig själv när kvarnen eller mjölkskummaren är klar. Ljudet analyseras i din iPhone och skickas aldrig. Du kan alltid trycka själv i stället.

EN ÄNDRING I TAGET
Säg om shoten var sur, balanserad eller bitter. Coachen tittar på tiden, vikten och dina senaste shots och föreslår en enda ändring.

UPP TILL 66 DRYCKER
Espresso, americano, filterkaffe, cold-pressed, mjölkdrycker och iskaffe, med 42 recept. Bocka av vad du har i köket och se vad du kan göra, eller bygg en egen dryck.

VARJE KAFFE BEHÅLLER SINA INSTÄLLNINGAR
Malning, temperatur och rostdatum följer påsen. Fotografera streckkoden så kan Luxe slå upp kaffet.

OCH DESSUTOM
• Rengöring, avkalkning och vad lampan betyder
• Arton koppar att hälla i
• En kort meny för dina gäster
• Fungerar offline, utom filmerna och streckkodssökningen

Gratis, utan konto och utan reklam.

För modellerna ES301, ES351, ES352, ES501, ES601 och ES701. Luxe ansluter inte till maskinen: appen lyssnar, eller så anger du värdena.

Luxe är en fristående app. SharkNinja har varken gjort, granskat eller godkänt den. Ninja och Ninja Luxe är varumärken som tillhör sin ägare.''',
 dict(home='Välj en dryck. Luxe visar vägen.', shot='Hör pumpen och tar tiden.', coach='Säg hur det smakade. Ändra en sak.', grind='Rätt inställning i varje steg.', kitchen='Drycker av det du har hemma.', beans='Varje kaffe behåller sin malning.', cup='I din favoritkopp.'))

for lang, x in L.items():
    for k, most in (('subtitle', 30), ('promo', 170), ('keywords', 100), ('description', 4000)):
        assert len(x[k]) <= most, (lang, k, len(x[k]))
    assert 'ninja' not in x['keywords'].lower() and 'android' not in json.dumps(x).lower()
pathlib.Path(__file__).with_name('texts.json').write_text(json.dumps(L, ensure_ascii=False, indent=1) + '\n')
print({l: (len(x['subtitle']), len(x['promo']), len(x['keywords']), len(x['description'])) for l, x in L.items()})
