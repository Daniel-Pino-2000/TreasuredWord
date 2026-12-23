# Google Play store listing

The text and graphics of TreasuredWord's default (en-US) store listing in Play Console
(**Grow users → Store presence → Store listings → Default store listing**). Change them here and
in Play Console together, so the repo matches what users see.

## Text

The title carries "Bible" so the app shows up in Bible searches (#338): on Play the title is the
strongest search signal. Play's metadata policy allows a plain description like this, but not
"best", "#1", emojis or all-caps words, and "free" only outside the title, icon and developer
name. The full description writes the name once as two words, "TreasuredWord (Treasured Word)",
for people who search for it that way.

The texts describe **1.10** (#441), the release after 1.9 (#390). On top of 1.9's Memorize,
audio, licensed Bibles and search by meaning, they add the ESV (#377), audio in more versions
(#432, #537, #422), Tyndale's study notes and two classic commentaries (#487, #503), Compare
versions (#436), and Memorize's daily verse with its evening reminder. Change them only
together with the release that changes what they promise, so the listing never describes features
the installed app lacks: **enter these with the 1.10 release, not before.**

- Licensed versions are named only as versions. The credit line says they're "used by permission
  of The Lockman Foundation" and the ESV "by permission of Crossway", and YouVersion is never
  named (`docs/bible-licensing.md`). If 1.10 ships without the ESV (#562), take the ESV out of
  every language's licensed-versions and audio bullets and the Crossway credit.
- The audio bullet names every recorded version; the Luther 1912 says "most chapters", because 76
  chapters have no recording (`docs/bible-licensing.md`, Audio).
- The study notes and commentaries are in English only, so every language says so.
- To stay under 4,000 characters (French is at 3,993), 1.10 dropped "Pick up where you left off"
  and "Answers appear as they're written", and Compare joined the search bullet.
- Memorize sits under STUDY rather than a new all-caps heading.

**App name** (30 max): TreasuredWord: Bible App

**Short description** (80 max):

> Read the Bible offline, memorize verses, take notes and ask the Bible Helper.

**Full description** (4000 max):

```text
TreasuredWord (Treasured Word) is a free Bible reading app with no ads and no tracking.

READ
• Download free Bible translations in many languages and read them offline.
• Also the NASB 2020, NASB 1995, Amplified Bible (AMP) and English Standard Version (ESV) in English, and La Biblia de las Américas (LBLA) and Nueva Biblia de las Américas (NBLA) in Spanish. They need an internet connection.
• Listen to chapters read aloud: the BSB, KJV and ESV in English, the Reina-Valera 1909 in Spanish, the Luther Bible 1912 in German (most chapters), and Bibles in Korean and Chinese. At the speed you choose, even with the screen off.
• Search the Bible by word in any version, and compare a verse across versions.
• A verse of the day, with an optional daily reminder and a home screen widget.

STUDY
• Highlight verses in five colors.
• Write notes on one verse or several.
• Free study notes from Tyndale House Publishers on each verse and book, and the classic commentaries of Matthew Henry and Jamieson-Fausset-Brown, in English.
• Search by meaning finds verses about what you searched, even when they use other words, and key passages for many topics.
• Memorize: save verses to learn by heart. Each day you practice one with a short game. There are seven, such as Fill the gaps, Unscramble and Lamp.
• Each verse comes back for review after 1, 2, 4, 7, 14 and 30 days, until you know it by heart. A home screen widget shows today's verse, and an optional evening reminder tells you when one is due.
• "About this book" links each book to its GotQuestions.org summary and its BibleProject overview video. Home and "About this book" also show BibleProject's videos for the chapter you're reading.

ASK
• The Bible Helper answers questions about the Bible and the Christian faith, in the Ask tab. Each answer cites the verses it rests on, and shows them in your translation.
• When a search sounds like something to talk through, Search offers to ask the Bible Helper.
• It answers in line with the Baptist Faith and Message 2000.
• The Bible Helper is an AI and can be wrong. Check what it says against Scripture.
• It needs a free account and an internet connection, and there's a daily limit of questions. You can report an answer from inside the app.

SHARE
• Share a verse as an image, in the style and size you choose, or on your own photo.
• Save it to your photos or set it as your wallpaper, with an optional new verse wallpaper every day.

YOURS
• No account needed to read, highlight, write notes and memorize: without one, everything you create stays on your phone.
• Or create a free account to sync your highlights, notes, Memorize list and reading position between devices. You can delete it at any time from inside the app.
• Six color themes, each in light and dark, adjustable text size, and a layout that works in landscape.
• Available in English, Spanish, Portuguese, French, German, Indonesian, Filipino, Swahili, Korean and Simplified Chinese.

Bible translations come from bible.helloao.org; the NASB, AMP, LBLA and NBLA are used by permission of The Lockman Foundation, and the ESV by permission of Crossway. The verse of the day comes from OurManna. BibleProject videos are by BibleProject, their author and owner. GotQuestions.org and BibleProject content opens on their own sites and apps; TreasuredWord isn't affiliated with either.
```

## Translated listings

Play Console → Grow users → Store presence → Store listings → Default store listing →
**Manage translations → Add your own translations**, one per language the app is translated into.
Someone searching "Biblia" or "Alkitab" only finds a listing in their language, so each title and
short description has "Bible" in that language. Feature names match the app's own strings
(`ai_helper_title`, `title_ask`, `about_book_open`, `verse_of_the_day`, `label_memorize`,
`practice_game_*`, `search_section_key_passages`, `title_home`, `title_search`). The graphics are
shared with the default listing.

First sent for review on 2026-11-26 with the new title and icon (#338, #368). The 1.9 short and
full descriptions, in every language, went in with the 1.9 production release on 2026-11-28
(#390). The 1.10 full descriptions (#441) are here, ready but not entered; the short descriptions
didn't change. Every short description is within 80 characters and every full description within
4,000.

### German (de-DE)

**App name:** TreasuredWord: Bibel-App

**Short description:**

> Lies die Bibel offline, lerne Verse auswendig und frag den Bibelhelfer.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) ist eine kostenlose Bibel-App ohne Werbung und ohne Tracking.

LESEN
• Lade kostenlose Bibelübersetzungen in vielen Sprachen herunter und lies sie offline.
• Außerdem die NASB 2020, NASB 1995, Amplified Bible (AMP) und English Standard Version (ESV) auf Englisch sowie La Biblia de las Américas (LBLA) und Nueva Biblia de las Américas (NBLA) auf Spanisch. Sie brauchen eine Internetverbindung.
• Hör dir Kapitel vorgelesen an: die Lutherbibel 1912 auf Deutsch (die meisten Kapitel), BSB, KJV und ESV auf Englisch, die Reina-Valera 1909 auf Spanisch sowie Bibeln auf Koreanisch und Chinesisch. Im Tempo deiner Wahl, auch bei ausgeschaltetem Bildschirm.
• Durchsuche die Bibel nach Wörtern, in jeder Übersetzung, und vergleiche einen Vers in mehreren Übersetzungen.
• Ein Vers des Tages, mit optionaler täglicher Erinnerung und einem Widget für den Startbildschirm.

STUDIEREN
• Markiere Verse in fünf Farben.
• Schreib Notizen zu einem Vers oder zu mehreren.
• Kostenlose Studienanmerkungen von Tyndale House Publishers zu jedem Vers und Buch sowie die klassischen Kommentare von Matthew Henry und Jamieson-Fausset-Brown, auf Englisch.
• Die Suche nach Bedeutung findet Verse zu dem, was du suchst, auch wenn sie andere Wörter verwenden, und wichtige Bibelstellen zu vielen Themen.
• Merkverse: Speichere Verse, die du auswendig lernen willst. Jeden Tag übst du einen mit einem kurzen Spiel. Es gibt sieben, etwa „Lücken füllen“, „Buchstabensalat“ und „Lampe“.
• Jeder Vers kommt nach 1, 2, 4, 7, 14 und 30 Tagen zur Wiederholung, bis du ihn auswendig kannst. Ein Widget zeigt den heutigen Merkvers, und eine optionale Erinnerung am Abend sagt dir, wenn einer fällig ist.
• „Über dieses Buch“ verlinkt jedes Buch mit seiner Zusammenfassung auf GotQuestions.org und seinem Übersichtsvideo von BibleProject. „Start“ und „Über dieses Buch“ zeigen auch die Videos von BibleProject zum Kapitel, das du gerade liest.

FRAGEN
• Der Bibelhelfer beantwortet im Tab „Fragen“ Fragen zur Bibel und zum christlichen Glauben. Jede Antwort nennt die Verse, auf die sie sich stützt, und zeigt sie in deiner Übersetzung.
• Klingt eine Suche nach etwas, worüber man reden sollte, bietet die Suche den Bibelhelfer an.
• Er antwortet im Einklang mit dem Bekenntnis „Baptist Faith and Message 2000“.
• Der Bibelhelfer ist eine KI und kann sich irren. Prüfe, was er sagt, an der Heiligen Schrift.
• Er braucht ein kostenloses Konto und eine Internetverbindung, und die Zahl der Fragen pro Tag ist begrenzt. Du kannst eine Antwort direkt in der App melden.

TEILEN
• Teile einen Vers als Bild, in Stil und Größe deiner Wahl oder auf deinem eigenen Foto.
• Speichere ihn in deinen Fotos oder mach ihn zum Hintergrundbild, auf Wunsch jeden Tag mit einem neuen Vers.

DEINS
• Zum Lesen, Markieren, für Notizen und Merkverse brauchst du kein Konto: Ohne Konto bleibt alles, was du erstellst, auf deinem Handy.
• Oder erstelle ein kostenloses Konto, um Markierungen, Notizen, Merkverse und deine Leseposition zwischen Geräten zu synchronisieren. Du kannst es jederzeit in der App löschen.
• Sechs Farbthemen, jeweils hell und dunkel, anpassbare Textgröße und ein Layout, das auch im Querformat funktioniert.
• Verfügbar auf Englisch, Spanisch, Portugiesisch, Französisch, Deutsch, Indonesisch, Filipino, Suaheli, Koreanisch und vereinfachtem Chinesisch.

Die Bibelübersetzungen stammen von bible.helloao.org; NASB, AMP, LBLA und NBLA mit Genehmigung der Lockman Foundation, die ESV mit Genehmigung von Crossway. Der Vers des Tages stammt von OurManna. Die Videos von BibleProject stammen von BibleProject, ihrem Urheber und Eigentümer. Inhalte von GotQuestions.org und BibleProject öffnen sich auf deren eigenen Websites und Apps; TreasuredWord ist mit keinem von beiden verbunden.
```

</details>

### Spanish (es-ES, es-419, es-US)

The same text in all three Spanish listings (Spain, Latin America, United States), so Spanish
speakers outside Spain don't get the English listing.


**App name:** TreasuredWord: Santa Biblia

**Short description:**

> Lee la Biblia sin conexión, memoriza versículos y pregunta al Ayudante bíblico.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) es una app gratuita para leer la Biblia, sin anuncios y sin rastreo.

LEER
• Descarga traducciones gratuitas de la Biblia en muchos idiomas y léelas sin conexión.
• También La Biblia de las Américas (LBLA) y la Nueva Biblia de las Américas (NBLA) en español, y la NASB 2020, la NASB 1995, la Amplified Bible (AMP) y la English Standard Version (ESV) en inglés. Necesitan conexión a internet.
• Escucha capítulos leídos en voz alta: la Reina-Valera 1909 en español, la BSB, la KJV y la ESV en inglés, la Biblia de Lutero 1912 en alemán (la mayoría de los capítulos) y Biblias en coreano y chino. A la velocidad que elijas, incluso con la pantalla apagada.
• Busca palabras en la Biblia, en cualquier versión, y compara un versículo en varias versiones.
• Un versículo del día, con un recordatorio diario opcional y un widget para la pantalla de inicio.

ESTUDIAR
• Resalta versículos en cinco colores.
• Escribe notas sobre un versículo o varios.
• Notas de estudio gratuitas de Tyndale House Publishers sobre cada versículo y libro, y los comentarios clásicos de Matthew Henry y Jamieson-Fausset-Brown, en inglés.
• La búsqueda por significado encuentra versículos sobre lo que buscas, aunque usen otras palabras, y pasajes clave para muchos temas.
• Memorizar: guarda versículos para aprenderlos de memoria. Cada día practicas uno con un juego corto. Hay siete, como Completa los huecos, Descifra y Lámpara.
• Cada versículo vuelve para repasarlo a los 1, 2, 4, 7, 14 y 30 días, hasta que te lo sepas de memoria. Un widget muestra el versículo de hoy, y un recordatorio opcional por la noche te avisa cuando toca repasar uno.
• «Acerca de este libro» enlaza cada libro con su resumen en GotQuestions.org y su video de introducción de BibleProject. Inicio y «Acerca de este libro» también muestran los videos de BibleProject del capítulo que estás leyendo.

PREGUNTAR
• El Ayudante bíblico responde preguntas sobre la Biblia y la fe cristiana, en la pestaña Preguntar. Cada respuesta cita los versículos en los que se basa y los muestra en tu traducción.
• Cuando una búsqueda suena a algo para conversar, Buscar te ofrece preguntarle al Ayudante bíblico.
• Responde de acuerdo con la Fe y Mensaje Bautista 2000.
• El Ayudante bíblico es una IA y puede equivocarse. Compara lo que dice con las Escrituras.
• Necesita una cuenta gratuita y conexión a internet, y hay un límite diario de preguntas. Puedes reportar una respuesta desde la app.

COMPARTIR
• Comparte un versículo como imagen, con el estilo y el tamaño que elijas, o sobre tu propia foto.
• Guárdalo en tus fotos o ponlo como fondo de pantalla, con un versículo nuevo cada día si quieres.

TUYO
• No necesitas cuenta para leer, resaltar, escribir notas y memorizar: sin ella, todo lo que creas se queda en tu teléfono.
• O crea una cuenta gratuita para sincronizar tus resaltados, notas, versículos para memorizar y posición de lectura entre dispositivos. Puedes eliminarla en cualquier momento desde la app.
• Seis temas de color, cada uno en claro y oscuro, tamaño de texto ajustable y un diseño que funciona en horizontal.
• Disponible en inglés, español, portugués, francés, alemán, indonesio, filipino, suajili, coreano y chino simplificado.

Las traducciones de la Biblia vienen de bible.helloao.org; la LBLA, la NBLA, la NASB y la AMP se usan con permiso de The Lockman Foundation, y la ESV con permiso de Crossway. El versículo del día viene de OurManna. Los videos de BibleProject son de BibleProject, su autor y propietario. El contenido de GotQuestions.org y BibleProject se abre en sus propios sitios y apps; TreasuredWord no está afiliada a ninguno de los dos.
```

</details>

### French (France) (fr-FR)

**App name:** TreasuredWord : la Bible

**Short description:**

> Lisez la Bible hors ligne, mémorisez des versets et posez vos questions.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) est une appli gratuite de lecture de la Bible, sans publicité et sans pistage.

LIRE
• Téléchargez des traductions gratuites de la Bible dans de nombreuses langues et lisez-les hors ligne.
• Aussi la NASB 2020, la NASB 1995, l'Amplified Bible (AMP) et l'English Standard Version (ESV) en anglais, et La Biblia de las Américas (LBLA) et la Nueva Biblia de las Américas (NBLA) en espagnol. Elles demandent une connexion Internet.
• Écoutez des chapitres lus à voix haute : la BSB, la KJV et l'ESV en anglais, la Reina-Valera 1909 en espagnol, la Bible de Luther 1912 en allemand (la plupart des chapitres), et des Bibles en coréen et en chinois. À la vitesse de votre choix, même écran éteint.
• Cherchez des mots dans la Bible, dans toutes les versions, et comparez un verset entre plusieurs versions.
• Un verset du jour, avec un rappel quotidien facultatif et un widget pour l'écran d'accueil.

ÉTUDIER
• Surlignez des versets en cinq couleurs.
• Écrivez des notes sur un ou plusieurs versets.
• Des notes d'étude gratuites de Tyndale House Publishers sur chaque verset et livre, et les commentaires classiques de Matthew Henry et de Jamieson-Fausset-Brown, en anglais.
• La recherche par le sens trouve des versets liés à ce que vous cherchez, même s'ils emploient d'autres mots, et des passages clés pour de nombreux thèmes.
• Mémoriser : gardez des versets à apprendre par cœur. Chaque jour, vous en travaillez un avec un petit jeu. Il y en a sept, comme Texte à trous, Lettres mêlées et Lampe.
• Chaque verset revient en révision après 1, 2, 4, 7, 14 et 30 jours, jusqu'à ce que vous le sachiez par cœur. Un widget affiche le verset à mémoriser du jour, et un rappel facultatif le soir vous prévient s'il faut réviser.
• « À propos de ce livre » relie chaque livre à son résumé sur GotQuestions.org et à sa vidéo de présentation de BibleProject. L'Accueil et « À propos de ce livre » montrent aussi les vidéos de BibleProject sur le chapitre que vous lisez.

DEMANDER
• L'Assistant biblique répond aux questions sur la Bible et la foi chrétienne, dans l'onglet Demander. Chaque réponse cite les versets sur lesquels elle s'appuie et les affiche dans votre traduction.
• Quand une recherche ressemble à un sujet dont il vaut mieux parler, Rechercher vous propose de demander à l'Assistant biblique.
• Il répond en accord avec la confession de foi baptiste « Baptist Faith and Message 2000 ».
• L'Assistant biblique est une IA et peut se tromper. Vérifiez ce qu'il dit à la lumière de l'Écriture.
• Il nécessite un compte gratuit et une connexion Internet, et le nombre de questions par jour est limité. Vous pouvez signaler une réponse depuis l'appli.

PARTAGER
• Partagez un verset en image, dans le style et la taille de votre choix, ou sur votre propre photo.
• Enregistrez-le dans vos photos ou mettez-le en fond d'écran, avec un nouveau verset chaque jour si vous le souhaitez.

À VOUS
• Aucun compte n'est nécessaire pour lire, surligner, écrire des notes et mémoriser : sans compte, tout ce que vous créez reste sur votre téléphone.
• Ou créez un compte gratuit pour synchroniser vos surlignages, vos notes, vos versets à mémoriser et votre position de lecture entre vos appareils. Vous pouvez le supprimer à tout moment depuis l'appli.
• Six thèmes de couleur, chacun en clair et en sombre, une taille de texte réglable et une mise en page adaptée au mode paysage.
• Disponible en anglais, espagnol, portugais, français, allemand, indonésien, filipino, swahili, coréen et chinois simplifié.

Les traductions de la Bible proviennent de bible.helloao.org ; la NASB, l'AMP, la LBLA et la NBLA sont utilisées avec la permission de The Lockman Foundation, et l'ESV avec la permission de Crossway. Le verset du jour vient d'OurManna. Les vidéos de BibleProject sont de BibleProject, leur auteur et propriétaire. Les contenus de GotQuestions.org et de BibleProject s'ouvrent sur leurs propres sites et applis ; TreasuredWord n'est affiliée à aucun des deux.
```

</details>

### Portuguese (Brazil) (pt-BR)

**App name:** TreasuredWord: Bíblia Sagrada

**Short description:**

> Leia a Bíblia offline, memorize versículos e pergunte ao Ajudante bíblico.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) é um app gratuito para ler a Bíblia, sem anúncios e sem rastreamento.

LER
• Baixe traduções gratuitas da Bíblia em vários idiomas e leia offline.
• Também a NASB 2020, a NASB 1995, a Amplified Bible (AMP) e a English Standard Version (ESV) em inglês, e La Biblia de las Américas (LBLA) e a Nueva Biblia de las Américas (NBLA) em espanhol. Elas precisam de internet.
• Ouça capítulos lidos em voz alta: a BSB, a KJV e a ESV em inglês, a Reina-Valera 1909 em espanhol, a Bíblia de Lutero 1912 em alemão (a maioria dos capítulos) e Bíblias em coreano e chinês. Na velocidade que escolher, mesmo com a tela desligada.
• Pesquise palavras na Bíblia, em qualquer versão, e compare um versículo em várias versões.
• Um versículo do dia, com lembrete diário opcional e um widget para a tela inicial.

ESTUDAR
• Destaque versículos em cinco cores.
• Escreva anotações sobre um ou vários versículos.
• Notas de estudo gratuitas da Tyndale House Publishers sobre cada versículo e livro, e os comentários clássicos de Matthew Henry e Jamieson-Fausset-Brown, em inglês.
• A busca por significado encontra versículos sobre o que você pesquisou, mesmo quando usam outras palavras, e passagens-chave para muitos temas.
• Memorizar: guarde versículos para aprender de cor. A cada dia você pratica um com um jogo curto. São sete, como Complete as lacunas, Desembaralhe e Lâmpada.
• Cada versículo volta para revisão depois de 1, 2, 4, 7, 14 e 30 dias, até você saber de cor. Um widget mostra o versículo de hoje, e um lembrete opcional à noite avisa quando um versículo precisa de revisão.
• "Sobre este livro" liga cada livro ao resumo dele no GotQuestions.org e ao vídeo de visão geral do BibleProject. O Início e "Sobre este livro" também mostram os vídeos do BibleProject sobre o capítulo que você está lendo.

PERGUNTAR
• O Ajudante bíblico responde perguntas sobre a Bíblia e a fé cristã, na aba Perguntar. Cada resposta cita os versículos em que se baseia e os mostra na sua tradução.
• Quando uma pesquisa parece algo para conversar, a Busca oferece perguntar ao Ajudante bíblico.
• Ele responde de acordo com a Fé e Mensagem Batista 2000.
• O Ajudante bíblico é uma IA e pode errar. Confira o que ele diz com as Escrituras.
• Ele precisa de uma conta gratuita e de conexão à internet, e há um limite diário de perguntas. Você pode reportar uma resposta pelo app.

COMPARTILHAR
• Compartilhe um versículo como imagem, no estilo e tamanho que escolher, ou na sua própria foto.
• Salve nas suas fotos ou use como papel de parede, com um versículo novo todo dia, se quiser.

SEU
• Não precisa de conta para ler, destacar, escrever anotações e memorizar: sem conta, tudo o que você cria fica no seu celular.
• Ou crie uma conta gratuita para sincronizar destaques, anotações, versículos para memorizar e a posição de leitura entre aparelhos. Você pode excluí-la a qualquer momento pelo app.
• Seis temas de cores, cada um claro e escuro, tamanho de texto ajustável e um layout que funciona na horizontal.
• Disponível em inglês, espanhol, português, francês, alemão, indonésio, filipino, suaíli, coreano e chinês simplificado.

As traduções da Bíblia vêm de bible.helloao.org; a NASB, a AMP, a LBLA e a NBLA são usadas com permissão da The Lockman Foundation, e a ESV com permissão da Crossway. O versículo do dia vem do OurManna. Os vídeos do BibleProject são do BibleProject, seu autor e proprietário. O conteúdo do GotQuestions.org e do BibleProject abre nos sites e apps deles; o TreasuredWord não é afiliado a nenhum dos dois.
```

</details>

### Indonesian (id)

**App name:** TreasuredWord: Alkitab

**Short description:**

> Baca Alkitab offline, hafalkan ayat, buat catatan, dan tanya Asisten Alkitab.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) adalah aplikasi baca Alkitab gratis, tanpa iklan dan tanpa pelacakan.

BACA
• Unduh terjemahan Alkitab gratis dalam banyak bahasa dan baca secara offline.
• Juga NASB 2020, NASB 1995, Amplified Bible (AMP), dan English Standard Version (ESV) dalam bahasa Inggris, serta La Biblia de las Américas (LBLA) dan Nueva Biblia de las Américas (NBLA) dalam bahasa Spanyol. Semuanya memerlukan internet.
• Dengarkan pasal dibacakan: BSB, KJV, dan ESV dalam bahasa Inggris, Reina-Valera 1909 dalam bahasa Spanyol, Alkitab Luther 1912 dalam bahasa Jerman (sebagian besar pasal), serta Alkitab dalam bahasa Korea dan Tionghoa. Dengan kecepatan pilihan Anda, bahkan saat layar mati.
• Cari kata di Alkitab, dalam versi apa pun, dan bandingkan satu ayat di beberapa versi.
• Ayat Hari Ini, dengan pengingat harian opsional dan widget layar utama.

PELAJARI
• Sorot ayat dengan lima warna.
• Tulis catatan untuk satu ayat atau beberapa ayat.
• Catatan studi gratis dari Tyndale House Publishers untuk setiap ayat dan kitab, serta tafsiran klasik Matthew Henry dan Jamieson-Fausset-Brown, dalam bahasa Inggris.
• Pencarian menurut makna menemukan ayat yang terkait dengan yang Anda cari, meski memakai kata lain, serta ayat-ayat kunci untuk banyak topik.
• Hafalan: simpan ayat untuk dihafal. Setiap hari Anda melatih satu ayat dengan permainan singkat. Ada tujuh, seperti Isi yang kosong, Susun Huruf, dan Pelita.
• Setiap ayat kembali untuk diulang setelah 1, 2, 4, 7, 14, dan 30 hari, sampai Anda hafal. Widget menampilkan ayat hafalan hari ini, dan pengingat malam opsional memberi tahu saat ada ayat yang perlu diulang.
• "Tentang kitab ini" menautkan setiap kitab ke ringkasannya di GotQuestions.org dan video ikhtisarnya dari BibleProject. Beranda dan "Tentang kitab ini" juga menampilkan video BibleProject untuk pasal yang sedang Anda baca.

TANYA
• Asisten Alkitab menjawab pertanyaan tentang Alkitab dan iman Kristen di tab Tanya. Setiap jawaban mengutip ayat yang menjadi dasarnya dan menampilkannya dalam terjemahan Anda.
• Jika pencarian Anda terdengar seperti hal yang perlu dibicarakan, Cari menawarkan untuk bertanya kepada Asisten Alkitab.
• Jawabannya sejalan dengan Baptist Faith and Message 2000.
• Asisten Alkitab adalah AI dan bisa keliru. Ujilah jawabannya dengan Firman Tuhan.
• Fitur ini memerlukan akun gratis dan koneksi internet, dan ada batas pertanyaan harian. Anda dapat melaporkan jawaban langsung dari aplikasi.

BAGIKAN
• Bagikan ayat sebagai gambar, dengan gaya dan ukuran pilihan Anda, atau di atas foto Anda sendiri.
• Simpan ke galeri atau jadikan wallpaper, dengan ayat baru setiap hari jika Anda mau.

MILIK ANDA
• Tidak perlu akun untuk membaca, menyorot, menulis catatan, dan menghafal: tanpa akun, semua yang Anda buat tetap ada di ponsel Anda.
• Atau buat akun gratis untuk menyinkronkan sorotan, catatan, hafalan, dan posisi baca antarperangkat. Anda dapat menghapusnya kapan saja dari dalam aplikasi.
• Enam tema warna, masing-masing terang dan gelap, ukuran teks yang dapat diatur, dan tata letak yang berfungsi dalam mode lanskap.
• Tersedia dalam bahasa Inggris, Spanyol, Portugis, Prancis, Jerman, Indonesia, Filipino, Swahili, Korea, dan Mandarin Sederhana.

Terjemahan Alkitab berasal dari bible.helloao.org; NASB, AMP, LBLA, dan NBLA digunakan dengan izin The Lockman Foundation, dan ESV dengan izin Crossway. Ayat Hari Ini berasal dari OurManna. Video BibleProject dibuat oleh BibleProject, pencipta dan pemiliknya. Konten GotQuestions.org dan BibleProject dibuka di situs dan aplikasi mereka sendiri; TreasuredWord tidak berafiliasi dengan keduanya.
```

</details>

### Filipino (fil)

**App name:** TreasuredWord: Bibliya

**Short description:**

> Basahin ang Bibliya offline, magsaulo ng mga talata, at magtanong tungkol dito.

<details><summary>Full description</summary>

```text
Ang TreasuredWord (Treasured Word) ay libreng app sa pagbabasa ng Bibliya, walang ads at walang tracking.

MAGBASA
• Mag-download ng mga libreng salin ng Bibliya sa maraming wika at basahin ang mga ito offline.
• Pati ang NASB 2020, NASB 1995, Amplified Bible (AMP) at English Standard Version (ESV) sa Ingles, at ang La Biblia de las Américas (LBLA) at Nueva Biblia de las Américas (NBLA) sa Espanyol. Kailangan ng mga ito ng internet.
• Pakinggan ang mga kabanatang binabasa nang malakas: ang BSB, KJV at ESV sa Ingles, ang Reina-Valera 1909 sa Espanyol, ang Luther Bible 1912 sa Aleman (karamihan ng kabanata), at mga Bibliya sa Koreano at Tsino. Sa bilis na gusto mo, kahit nakapatay ang screen.
• Maghanap ng mga salita sa Bibliya, sa anumang salin, at ihambing ang isang talata sa iba't ibang salin.
• Talata ng Araw, may opsyonal na paalala araw-araw at widget sa home screen.

MAG-ARAL
• Mag-highlight ng mga talata sa limang kulay.
• Magsulat ng tala sa isa o ilang talata.
• Libreng mga tala sa pag-aaral mula sa Tyndale House Publishers sa bawat talata at aklat, at ang mga klasikong komentaryo nina Matthew Henry at Jamieson-Fausset-Brown, sa Ingles.
• Ang paghahanap ayon sa kahulugan ay nakakahanap ng mga talatang kaugnay ng hinanap mo, kahit iba ang mga salita, at mga pangunahing talata para sa maraming paksa.
• Isaulo: mag-save ng mga talatang gusto mong isaulo. Araw-araw, magsasanay ka ng isang talata gamit ang isang maikling laro. May pito, tulad ng Punan ang patlang, Ayusin ang letra at Ilawan.
• Bumabalik ang bawat talata para balikan pagkalipas ng 1, 2, 4, 7, 14 at 30 araw, hanggang maisaulo mo ito. May widget na nagpapakita ng talatang isasaulo ngayon, at may opsyonal na paalala sa gabi kapag may talatang dapat balikan.
• Ang "Tungkol sa aklat na ito" ay nag-uugnay sa bawat aklat sa buod nito sa GotQuestions.org at sa overview video nito mula sa BibleProject. Ipinapakita rin ng Home at ng "Tungkol sa aklat na ito" ang mga video ng BibleProject para sa kabanatang binabasa mo.

MAGTANONG
• Sinasagot ng Katulong sa Bibliya ang mga tanong tungkol sa Bibliya at sa pananampalatayang Kristiyano, sa tab na Magtanong. Binabanggit ng bawat sagot ang mga talatang pinagbatayan nito at ipinapakita ang mga ito sa iyong salin.
• Kapag parang bagay na dapat pag-usapan ang hinahanap mo, iaalok ng Maghanap na magtanong sa Katulong sa Bibliya.
• Sumasagot ito ayon sa Baptist Faith and Message 2000.
• AI ang Katulong sa Bibliya at maaaring magkamali. Suriin ang sinasabi nito ayon sa Kasulatan.
• Kailangan nito ng libreng account at koneksyon sa internet, at may limitasyon sa dami ng tanong bawat araw. Maaari kang mag-ulat ng sagot mula sa loob ng app.

MAGBAHAGI
• Ibahagi ang isang talata bilang larawan, sa istilo at laking gusto mo, o sa sarili mong litrato.
• I-save ito sa iyong mga litrato o gawing wallpaper, na may bagong talata araw-araw kung gusto mo.

IYO
• Hindi kailangan ng account para magbasa, mag-highlight, magsulat ng tala at magsaulo: kung wala nito, mananatili sa iyong telepono ang lahat ng ginawa mo.
• O gumawa ng libreng account para i-sync ang iyong mga highlight, tala, talatang isasaulo at puwesto sa pagbabasa sa iba't ibang device. Maaari mo itong burahin anumang oras mula sa loob ng app.
• Anim na color theme, bawat isa ay may light at dark, naaayos na laki ng teksto, at layout na gumagana sa landscape.
• Available sa Ingles, Espanyol, Portuges, Pranses, Aleman, Indonesian, Filipino, Swahili, Koreano at Simplified Chinese.

Ang mga salin ng Bibliya ay mula sa bible.helloao.org; ginagamit ang NASB, AMP, LBLA at NBLA nang may pahintulot ng The Lockman Foundation, at ang ESV nang may pahintulot ng Crossway. Ang Talata ng Araw ay mula sa OurManna. Ang mga video ng BibleProject ay gawa ng BibleProject, ang may-akda at may-ari nito. Bumubukas ang nilalaman ng GotQuestions.org at BibleProject sa sarili nilang mga site at app; hindi kaanib ang TreasuredWord sa alinman sa kanila.
```

</details>

### Swahili (sw)

**App name:** TreasuredWord: Biblia

**Short description:**

> Soma Biblia bila intaneti, kariri mistari, andika madokezo na uliza maswali.

<details><summary>Full description</summary>

```text
TreasuredWord (Treasured Word) ni programu ya bure ya kusoma Biblia, bila matangazo na bila ufuatiliaji.

SOMA
• Pakua tafsiri za bure za Biblia katika lugha nyingi na uzisome bila intaneti.
• Pia NASB 2020, NASB 1995, Amplified Bible (AMP) na English Standard Version (ESV) kwa Kiingereza, na La Biblia de las Américas (LBLA) na Nueva Biblia de las Américas (NBLA) kwa Kihispania. Zinahitaji intaneti.
• Sikiliza sura zikisomwa kwa sauti: BSB, KJV na ESV kwa Kiingereza, Reina-Valera 1909 kwa Kihispania, Biblia ya Luther 1912 kwa Kijerumani (sura nyingi), na Biblia kwa Kikorea na Kichina. Kwa kasi unayochagua, hata skrini ikiwa imezimwa.
• Tafuta maneno katika Biblia, katika tafsiri yoyote, na linganisha mstari mmoja katika matoleo kadhaa.
• Mstari wa Siku, pamoja na kikumbusho cha kila siku ukipenda na wijeti ya skrini ya nyumbani.

JIFUNZE
• Weka alama kwenye mistari kwa rangi tano.
• Andika madokezo kwenye mstari mmoja au kadhaa.
• Maelezo ya kujifunza bila malipo kutoka Tyndale House Publishers kwa kila mstari na kitabu, na maoni ya kale ya Matthew Henry na Jamieson-Fausset-Brown, kwa Kiingereza.
• Utafutaji kwa maana unapata mistari inayohusiana na ulichotafuta, hata kama inatumia maneno mengine, na vifungu muhimu kwa mada nyingi.
• Kukariri: hifadhi mistari ya kujifunza kwa moyo. Kila siku unafanyia mazoezi mstari mmoja kwa mchezo mfupi. Kuna michezo saba, kama Jaza mapengo, Panga herufi na Taa.
• Kila mstari unarudi kwa marudio baada ya siku 1, 2, 4, 7, 14 na 30, hadi uukariri. Wijeti inaonyesha mstari wa leo wa kukariri, na kikumbusho cha jioni cha hiari kinakujulisha mstari unapohitaji marudio.
• "Kuhusu kitabu hiki" kinaunganisha kila kitabu na muhtasari wake kwenye GotQuestions.org na video yake ya utangulizi ya BibleProject. Nyumbani na "Kuhusu kitabu hiki" pia zinaonyesha video za BibleProject za sura unayosoma.

ULIZA
• Msaidizi wa Biblia anajibu maswali kuhusu Biblia na imani ya Kikristo, kwenye kichupo cha Uliza. Kila jibu linataja mistari linayoitegemea na kuionyesha katika tafsiri yako.
• Utafutaji wako ukionekana kuwa jambo la kuzungumzia, Tafuta inakupa nafasi ya kumuuliza Msaidizi wa Biblia.
• Anajibu kulingana na Baptist Faith and Message 2000.
• Msaidizi wa Biblia ni AI na anaweza kukosea. Pima anachosema kwa Maandiko.
• Anahitaji akaunti ya bure na muunganisho wa intaneti, na kuna kikomo cha maswali kwa siku. Unaweza kuripoti jibu ndani ya programu.

SHIRIKI
• Shiriki mstari kama picha, kwa mtindo na ukubwa unaochagua, au juu ya picha yako mwenyewe.
• Uhifadhi kwenye picha zako au uuweke kama mandhari ya simu, na mstari mpya kila siku ukipenda.

CHAKO
• Huhitaji akaunti ili kusoma, kuweka alama, kuandika madokezo na kukariri: bila akaunti, kila unachounda kinabaki kwenye simu yako.
• Au fungua akaunti ya bure ili kusawazisha alama, madokezo, mistari ya kukariri na mahali ulipofikia kusoma kati ya vifaa. Unaweza kuifuta wakati wowote ndani ya programu.
• Mandhari sita za rangi, kila moja kwa mwanga na giza, ukubwa wa maandishi unaoweza kubadilishwa, na mpangilio unaofanya kazi simu ikiwa imelazwa.
• Inapatikana kwa Kiingereza, Kihispania, Kireno, Kifaransa, Kijerumani, Kiindonesia, Kifilipino, Kiswahili, Kikorea na Kichina Kilichorahisishwa.

Tafsiri za Biblia zinatoka bible.helloao.org; NASB, AMP, LBLA na NBLA zinatumika kwa ruhusa ya The Lockman Foundation, na ESV kwa ruhusa ya Crossway. Mstari wa Siku unatoka OurManna. Video za BibleProject ni za BibleProject, mwandishi na mmiliki wake. Maudhui ya GotQuestions.org na BibleProject hufunguka kwenye tovuti na programu zao wenyewe; TreasuredWord haihusiani na yeyote kati yao.
```

</details>

### Korean (ko-KR)

**App name:** TreasuredWord: 성경

**Short description:**

> 오프라인으로 성경을 읽고, 구절을 암송하고, 메모를 남기고, 성경 도우미에게 물어보세요.

<details><summary>Full description</summary>

```text
TreasuredWord(Treasured Word)는 광고도 추적도 없는 무료 성경 읽기 앱이에요.

읽기
• 여러 언어의 무료 성경 번역본을 내려받아 오프라인으로 읽을 수 있어요.
• 영어 NASB 2020, NASB 1995, Amplified Bible(AMP), English Standard Version(ESV)과 스페인어 La Biblia de las Américas(LBLA), Nueva Biblia de las Américas(NBLA)도 있어요. 인터넷 연결이 필요해요.
• 장을 낭독으로 들어 보세요. 영어 BSB, KJV, ESV, 스페인어 Reina-Valera 1909, 독일어 루터 성경 1912(대부분의 장), 그리고 한국어와 중국어 성경이 있어요. 원하는 속도로, 화면이 꺼져도 계속 재생돼요.
• 어떤 번역본에서든 단어로 성경을 검색하고, 한 구절을 여러 번역본으로 비교해 보세요.
• 오늘의 말씀과 선택형 매일 알림, 홈 화면 위젯.

공부하기
• 구절을 다섯 가지 색으로 하이라이트하세요.
• 한 구절이나 여러 구절에 메모를 남기세요.
• Tyndale House Publishers의 무료 연구 노트로 각 구절과 책을 공부하고, Matthew Henry와 Jamieson-Fausset-Brown의 고전 주석도 읽어 보세요(영어).
• 의미 검색은 다른 단어를 쓰더라도 검색한 내용과 관련된 구절을 찾아 주고, 여러 주제의 핵심 구절도 보여 줘요.
• 암송: 외우고 싶은 구절을 저장하세요. 매일 한 구절을 짧은 게임으로 연습해요. 빈칸 채우기, 글자 맞추기, 등불 등 게임이 일곱 가지 있어요.
• 각 구절은 외울 때까지 1, 2, 4, 7, 14, 30일 뒤에 다시 복습하게 돼요. 위젯이 오늘의 암송 구절을 보여 주고, 원하면 복습할 구절이 있는 날 저녁에 알림을 받을 수 있어요.
• '이 책 소개'는 각 책을 GotQuestions.org의 요약과 BibleProject의 개관 영상으로 연결해요. 홈과 '이 책 소개'에서 지금 읽는 장의 BibleProject 영상도 볼 수 있어요.

질문하기
• 성경 도우미가 질문 탭에서 성경과 기독교 신앙에 관한 질문에 답해요. 모든 답변은 근거가 되는 구절을 인용하고, 사용 중인 번역본으로 보여 줘요.
• 검색한 내용이 함께 이야기해 볼 만한 고민처럼 보이면, 검색에서 성경 도우미에게 물어보도록 안내해요.
• 침례교 신앙과 메시지 2000(Baptist Faith and Message 2000)에 맞게 답해요.
• 성경 도우미는 AI라서 틀릴 수 있어요. 말씀에 비추어 확인하세요.
• 무료 계정과 인터넷 연결이 필요하고, 하루에 할 수 있는 질문 수가 정해져 있어요. 앱 안에서 답변을 신고할 수 있어요.

공유하기
• 원하는 스타일과 크기로, 또는 내 사진 위에 구절을 이미지로 공유하세요.
• 사진에 저장하거나 배경화면으로 설정하고, 원하면 매일 새 구절로 바꿀 수 있어요.

나만의 앱
• 읽기, 하이라이트, 메모, 암송에는 계정이 필요 없어요. 계정이 없으면 만든 모든 것이 휴대폰에만 남아요.
• 또는 무료 계정을 만들어 하이라이트, 메모, 암송 구절, 읽던 위치를 기기 간에 동기화하세요. 계정은 앱 안에서 언제든지 삭제할 수 있어요.
• 각각 라이트와 다크 모드가 있는 여섯 가지 색상 테마, 글자 크기 조절, 가로 모드에서도 잘 맞는 화면.
• 영어, 스페인어, 포르투갈어, 프랑스어, 독일어, 인도네시아어, 필리핀어, 스와힐리어, 한국어, 중국어 간체 지원.

성경 번역본은 bible.helloao.org에서 가져오며, NASB, AMP, LBLA, NBLA는 The Lockman Foundation의 허락을, ESV는 Crossway의 허락을 받아 사용해요. 오늘의 말씀은 OurManna에서 가져와요. BibleProject 영상의 저작자이자 소유자는 BibleProject예요. GotQuestions.org와 BibleProject 콘텐츠는 각자의 사이트와 앱에서 열리며, TreasuredWord는 두 곳 모두와 제휴 관계가 없어요.
```

</details>

### Chinese (Simplified) (zh-CN)

**App name:** TreasuredWord：圣经

**Short description:**

> 离线阅读圣经，背诵经文、写笔记，还能向圣经助手提问。

<details><summary>Full description</summary>

```text
TreasuredWord（Treasured Word）是一款免费的圣经阅读应用，没有广告，也不追踪你。

阅读
• 下载多种语言的免费圣经译本，离线阅读。
• 还有英文的 NASB 2020、NASB 1995、Amplified Bible（AMP）和 English Standard Version（ESV），以及西班牙文的 La Biblia de las Américas（LBLA）和 Nueva Biblia de las Américas（NBLA）。这些译本需要联网。
• 收听朗读的章节：英文 BSB、KJV 和 ESV，西班牙文 Reina-Valera 1909，德文路德圣经 1912（大部分章节），以及韩文和中文圣经。可选播放速度，关闭屏幕也会继续播放。
• 按字词搜索圣经，任何译本都可以，还能用多个译本对照同一节经文。
• 每日经文，可选每日提醒和主屏幕小部件。

学习
• 用五种颜色标记经文。
• 为一节或多节经文写笔记。
• Tyndale House Publishers 的免费研读注释，涵盖每节经文和每卷书；还有 Matthew Henry 和 Jamieson-Fausset-Brown 的经典注释，均为英文。
• 按意思搜索能找到与你搜索内容相关的经文，即使用词不同；还会为许多主题列出重点经文。
• 背诵：保存想背下来的经文。每天用一个小游戏练习一节。共有七个游戏，例如“填空”“字词重组”和“明灯”。
• 每节经文会在 1、2、4、7、14 和 30 天后再次复习，直到你背会为止。小部件显示今天的背诵经文；也可以开启晚间提醒，在有经文要复习时通知你。
• “关于这卷书”为每卷书链接 GotQuestions.org 上的概要和 BibleProject 的概览视频。“首页”和“关于这卷书”还会显示你正在读的那一章的 BibleProject 视频。

提问
• 圣经助手在“提问”标签页中回答关于圣经和基督教信仰的问题。每个回答都会引用所依据的经文，并用你所选的译本显示。
• 当你搜索的内容像是需要聊一聊的事时，“搜索”会建议你问问圣经助手。
• 它的回答与《浸信会信仰与信息 2000》（Baptist Faith and Message 2000）一致。
• 圣经助手是 AI，可能会出错。请用圣经来检验它所说的话。
• 需要免费账户和网络连接，每天的提问次数有限。你可以在应用内举报某个回答。

分享
• 把经文分享为图片，自选样式和尺寸，也可以用你自己的照片作背景。
• 保存到相册或设为壁纸，也可以选择每天换一节新经文。

属于你
• 阅读、标记、写笔记和背诵都无需账户：没有账户时，你创建的一切都只保存在手机上。
• 也可以创建免费账户，在设备之间同步标记、笔记、背诵经文和阅读位置。你可以随时在应用内删除账户。
• 六种颜色主题，均有浅色和深色模式，可调节字体大小，横屏也能正常使用。
• 支持英语、西班牙语、葡萄牙语、法语、德语、印度尼西亚语、菲律宾语、斯瓦希里语、韩语和简体中文。

圣经译本来自 bible.helloao.org；NASB、AMP、LBLA 和 NBLA 经 The Lockman Foundation 许可使用，ESV 经 Crossway 许可使用。每日经文来自 OurManna。BibleProject 视频的作者和所有者是 BibleProject。GotQuestions.org 和 BibleProject 的内容会在它们自己的网站和应用中打开；TreasuredWord 与两者均无关联。
```

</details>

Third-party sources are named and the listing says there's no affiliation, as `CLAUDE.md`
requires for GotQuestions.org and BibleProject. Avoid promotional words like "best" or "#1" in
the graphics; Play's metadata policy rejects them.

## Data safety

Play Console → Policy and programs → App content → **Data safety**. It must match
`docs/privacy-policy.md`: recheck it whenever the app starts sending data somewhere new.

- **Shared:** none. Cloudflare (Bible Helper, search by meaning) works as our service provider,
  and YouVersion only runs the chapter fetch or word search the user asked for, without the
  account.
- **Collected:** Personal info (name, email address, user IDs, for the account) and App activity
  (other user-generated content and other actions, for sync and the Bible Helper).
- **In-app search history** (added 2026-11-28 with 1.9, #390): collected, optional, for app
  functionality and analytics, and not processed ephemerally. Search words go to our server and
  Cloudflare (search by meaning) and to YouVersion (word search in the licensed Bibles); the server
  doesn't store them, but the reports people choose to send with "These results didn't help" are
  kept for 90 days.
- Encrypted in transit; accounts can be deleted from inside the app or through the privacy
  policy's "Deleting your account" link.

## Graphics

| Slot | File | Size |
|---|---|---|
| App icon | `../icon-source/playstore-icon-512.png` | 512×512 |
| Feature graphic | `feature-graphic.png` | 1024×500 |
| Phone screenshots | `screenshots/1-home.png` … `8-themes.png`, uploaded in that order | 1440×2560 |

Play only accepts phone screenshots in a 16:9 or 9:16 ratio, so the full-height S23 capture
(1080×2340) can't go up as it is. The December 2026 set (#441) frames each capture in a phone on
the feature graphic's brown, with an English caption above it in the feature graphic's fonts; the
same eight images go on all 11 listings, as decided in #441. `python
docs/play-store/make_screenshots.py FONT_DIR` rebuilds them from the raw captures in
`screenshots/raw-2026-12/`, which were taken on the emulator matched to the S23 (1080×2340, 480
dpi), signed in, with the status bar in demo mode (9:41), in English. They show only
public-domain text (BSB, KJV, Lutherbibel 1912, Reina-Valera 1909), never Lockman's or the ESV,
and no personal data. `4-bible-helper.png` is a real Bible Helper answer to the starter "How
should I pray?"; it's a screenshot, so it isn't labeled as AI-generated in Play's AI asset
declaration. Eight screenshots of 1080 px or more on each side keep the app eligible for Play's
promotions.

1. `1-home.png`: Home with the verse of the day, "A verse for every day"
2. `2-reader.png`: Psalm 23 in the BSB with two highlights and poetry indents
3. `3-search-by-meaning.png`: "I feel anxious" by meaning, with the Bible Helper card and key
   passages
4. `4-bible-helper.png`: the Bible Helper's answer with verse links
5. `5-memorize.png`: Memorize practice, the Unscramble game
6. `6-compare.png`: Compare versions on Psalm 23:1 (BSB, KJV, Luther 1912, Reina-Valera 1909)
7. `7-audio.png`: the audio player on Psalm 23 in the BSB
8. `8-themes.png`: Rose light, Sage dark and Ink dark, with the six themes' colors

The feature graphic is the app icon's open Bible on its brown tile (#368), with the name in Noto
Serif Bold and the tagline in Roboto, both as letter outlines. Its source is `feature-graphic.svg`;
`python docs/icon-source/make_icons.py` copies the icon's book into it and renders it at 1024×500
as an RGB PNG, since Play rejects feature graphics with transparency. The app icon and the feature
graphic were made with AI's help, so they're declared as AI-generated in Play's AI asset
declaration (#110, #368). The feature graphic's tagline, "Read, listen, study and memorize the Bible", replaced
"Read, highlight and keep notes on the Bible" in December 2026 (#441).
