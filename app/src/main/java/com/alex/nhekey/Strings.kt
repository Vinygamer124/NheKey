package com.alex.nhekey

/** Keyboard panel texts, shown in the language being typed. */
class Strings(line: String) {
  private val t = line.split('|')
  val menu = t[0]; val select = t[1]; val clips = t[2]; val settings = t[3]; val mode = t[4]; val all = t[5]
  val copy = t[6]; val cut = t[7]; val paste = t[8]; val clear = t[9]; val noClips = t[10]; val noEmoji = t[11]

  companion object {
    private val map = mapOf(
      "ko" to "메뉴|텍스트 선택|클립보드|설정|선택|전체 선택|복사|잘라내기|붙여넣기|기록 지우기|아직 복사한 항목이 없음|최근 이모지 없음",
      "ja" to "メニュー|テキスト選択|クリップボード|設定|選択|すべて選択|コピー|切り取り|貼り付け|履歴を消去|コピーした項目はありません|最近の絵文字はありません",
      "zh-hans" to "菜单|选择文本|剪贴板|设置|选择|全选|复制|剪切|粘贴|清除记录|尚未复制任何内容|没有最近使用的表情",
      "zh-hant" to "選單|選取文字|剪貼簿|設定|選取|全選|複製|剪下|貼上|清除紀錄|尚未複製任何內容|沒有最近使用的表情符號",
      "hi" to "मेनू|टेक्स्ट चुनें|क्लिपबोर्ड|सेटिंग|चुनें|सभी चुनें|कॉपी करें|काटें|चिपकाएँ|इतिहास मिटाएँ|अभी कुछ कॉपी नहीं किया गया|हाल का कोई इमोजी नहीं",
      "bn" to "মেনু|টেক্সট বাছুন|ক্লিপবোর্ড|সেটিংস|বাছুন|সব বাছুন|কপি|কাট|পেস্ট|ইতিহাস মুছুন|এখনও কিছু কপি করা হয়নি|সাম্প্রতিক ইমোজি নেই",
      "ta" to "மெனு|உரையைத் தேர்ந்தெடு|கிளிப்போர்டு|அமைப்புகள்|தேர்ந்தெடு|அனைத்தும்|நகலெடு|வெட்டு|ஒட்டு|வரலாற்றை அழி|இன்னும் எதுவும் நகலெடுக்கவில்லை|சமீபத்திய ஈமோஜி இல்லை",
      "th" to "เมนู|เลือกข้อความ|คลิปบอร์ด|การตั้งค่า|เลือก|เลือกทั้งหมด|คัดลอก|ตัด|วาง|ล้างประวัติ|ยังไม่มีรายการที่คัดลอก|ไม่มีอีโมจิล่าสุด",
      "ar" to "القائمة|تحديد النص|الحافظة|الإعدادات|تحديد|تحديد الكل|نسخ|قص|لصق|مسح السجل|لم يتم نسخ شيء بعد|لا توجد رموز تعبيرية حديثة",
      "fa" to "منو|انتخاب متن|کلیپ‌بورد|تنظیمات|انتخاب|انتخاب همه|کپی|برش|جای‌گذاری|پاک کردن تاریخچه|هنوز چیزی کپی نشده|ایموجی اخیری نیست",
      "ur" to "مینو|متن منتخب کریں|کلپ بورڈ|ترتیبات|منتخب کریں|سب منتخب کریں|کاپی|کٹ|پیسٹ|ہسٹری صاف کریں|ابھی کچھ کاپی نہیں ہوا|کوئی حالیہ ایموجی نہیں",
      "he" to "תפריט|בחירת טקסט|לוח העתקה|הגדרות|בחירה|בחר הכול|העתקה|גזירה|הדבקה|ניקוי היסטוריה|עדיין לא הועתק דבר|אין אמוג׳י אחרונים",
      "ru" to "Меню|Выделить текст|Буфер обмена|Настройки|Выделить|Выделить всё|Копировать|Вырезать|Вставить|Очистить историю|Пока ничего не скопировано|Нет недавних эмодзи",
      "uk" to "Меню|Виділити текст|Буфер обміну|Налаштування|Виділити|Виділити все|Копіювати|Вирізати|Вставити|Очистити історію|Ще нічого не скопійовано|Немає нещодавніх емодзі",
      "bg" to "Меню|Избор на текст|Клипборд|Настройки|Избиране|Избиране на всичко|Копиране|Изрязване|Поставяне|Изчистване на историята|Още нищо не е копирано|Няма скорошни емоджи",
      "sr" to "Мени|Изабери текст|Привремена меморија|Подешавања|Изабери|Изабери све|Копирај|Исеци|Налепи|Обриши историју|Још ништа није копирано|Нема недавних емоџија",
      "sr-latn" to "Meni|Izaberi tekst|Privremena memorija|Podešavanja|Izaberi|Izaberi sve|Kopiraj|Iseci|Nalepi|Obriši istoriju|Još ništa nije kopirano|Nema nedavnih emodžija",
      "el" to "Μενού|Επιλογή κειμένου|Πρόχειρο|Ρυθμίσεις|Επιλογή|Επιλογή όλων|Αντιγραφή|Αποκοπή|Επικόλληση|Διαγραφή ιστορικού|Δεν έχει αντιγραφεί κάτι|Δεν υπάρχουν πρόσφατα emoji",
      "af" to "Kieslys|Kies teks|Knipbord|Instellings|Kies|Kies alles|Kopieer|Knip|Plak|Vee geskiedenis uit|Nog niks gekopieer nie|Geen onlangse emoji nie",
      "ca" to "Menú|Selecciona text|Porta-retalls|Configuració|Selecciona|Selecciona-ho tot|Copia|Retalla|Enganxa|Esborra l’historial|Encara no s’ha copiat res|No hi ha emojis recents",
      "cs" to "Nabídka|Vybrat text|Schránka|Nastavení|Vybrat|Vybrat vše|Kopírovat|Vyjmout|Vložit|Vymazat historii|Zatím nic zkopírováno|Žádné nedávné emoji",
      "da" to "Menu|Vælg tekst|Udklipsholder|Indstillinger|Vælg|Vælg alt|Kopiér|Klip|Sæt ind|Ryd historik|Intet kopieret endnu|Ingen seneste emojis",
      "et" to "Menüü|Vali tekst|Lõikelaud|Seaded|Vali|Vali kõik|Kopeeri|Lõika|Kleebi|Kustuta ajalugu|Veel pole midagi kopeeritud|Hiljutisi emotikone pole",
      "fi" to "Valikko|Valitse teksti|Leikepöytä|Asetukset|Valitse|Valitse kaikki|Kopioi|Leikkaa|Liitä|Tyhjennä historia|Mitään ei ole vielä kopioitu|Ei viimeaikaisia emojeita",
      "hr" to "Izbornik|Odaberi tekst|Međuspremnik|Postavke|Odaberi|Odaberi sve|Kopiraj|Izreži|Zalijepi|Izbriši povijest|Još ništa nije kopirano|Nema nedavnih emojija",
      "hu" to "Menü|Szöveg kijelölése|Vágólap|Beállítások|Kijelölés|Összes kijelölése|Másolás|Kivágás|Beillesztés|Előzmények törlése|Még nincs másolt elem|Nincsenek legutóbbi emojik",
      "is" to "Valmynd|Velja texta|Klippiborð|Stillingar|Velja|Velja allt|Afrita|Klippa|Líma|Hreinsa feril|Ekkert afritað enn|Engin nýleg tjákn",
      "lt" to "Meniu|Pasirinkti tekstą|Iškarpinė|Nustatymai|Pasirinkti|Pasirinkti viską|Kopijuoti|Iškirpti|Įklijuoti|Išvalyti istoriją|Dar nieko nenukopijuota|Nėra naujausių jaustukų",
      "lv" to "Izvēlne|Atlasīt tekstu|Starpliktuve|Iestatījumi|Atlasīt|Atlasīt visu|Kopēt|Izgriezt|Ielīmēt|Notīrīt vēsturi|Vēl nekas nav nokopēts|Nav nesenu emocijzīmju",
      "ms" to "Menu|Pilih teks|Papan keratan|Tetapan|Pilih|Pilih semua|Salin|Potong|Tampal|Kosongkan sejarah|Belum ada yang disalin|Tiada emoji terkini",
      "no" to "Meny|Merk tekst|Utklippstavle|Innstillinger|Merk|Merk alt|Kopier|Klipp ut|Lim inn|Tøm loggen|Ingenting kopiert ennå|Ingen nylige emojier",
      "ro" to "Meniu|Selectează text|Clipboard|Setări|Selectează|Selectează tot|Copiază|Decupează|Inserează|Șterge istoricul|Nimic copiat încă|Niciun emoji recent",
      "sk" to "Ponuka|Vybrať text|Schránka|Nastavenia|Vybrať|Vybrať všetko|Kopírovať|Vystrihnúť|Prilepiť|Vymazať históriu|Zatiaľ nič skopírované|Žiadne nedávne emoji",
      "sl" to "Meni|Izberi besedilo|Odložišče|Nastavitve|Izberi|Izberi vse|Kopiraj|Izreži|Prilepi|Počisti zgodovino|Nič še ni kopirano|Ni nedavnih emojijev",
      "sq" to "Menyja|Zgjidh tekstin|Kujtesa e fragmenteve|Cilësimet|Zgjidh|Zgjidh të gjitha|Kopjo|Prit|Ngjit|Pastro historikun|Ende asgjë e kopjuar|Nuk ka emoji të fundit",
      "sv" to "Meny|Markera text|Urklipp|Inställningar|Markera|Markera alla|Kopiera|Klipp ut|Klistra in|Rensa historik|Inget har kopierats än|Inga senaste emojier",
      "sw" to "Menyu|Chagua maandishi|Ubao wa kunakili|Mipangilio|Chagua|Chagua zote|Nakili|Kata|Bandika|Futa historia|Bado hakuna kilichonakiliwa|Hakuna emoji za hivi karibuni",
      "vi" to "Menu|Chọn văn bản|Bảng nhớ tạm|Cài đặt|Chọn|Chọn tất cả|Sao chép|Cắt|Dán|Xoá lịch sử|Chưa có nội dung đã sao chép|Chưa có emoji gần đây",
      "en" to "Menu|Select text|Clipboard|Settings|Select|Select all|Copy|Cut|Paste|Clear history|Nothing copied yet|No recent emoji",
      "id" to "Menu|Pilih teks|Papan klip|Setelan|Pilih|Pilih semua|Salin|Potong|Tempel|Hapus riwayat|Belum ada yang disalin|Belum ada emoji terbaru",
      "es" to "Menú|Seleccionar texto|Portapapeles|Ajustes|Seleccionar|Seleccionar todo|Copiar|Cortar|Pegar|Borrar historial|Aún no has copiado nada|No hay emojis recientes",
      "pt" to "Menu|Selecionar texto|Área de transferência|Configurações|Selecionar|Selecionar tudo|Copiar|Recortar|Colar|Limpar histórico|Nada copiado ainda|Nenhum emoji recente",
      "fr" to "Menu|Sélectionner du texte|Presse-papiers|Paramètres|Sélectionner|Tout sélectionner|Copier|Couper|Coller|Effacer l’historique|Rien de copié pour l’instant|Aucun emoji récent",
      "de" to "Menü|Text auswählen|Zwischenablage|Einstellungen|Auswählen|Alles auswählen|Kopieren|Ausschneiden|Einfügen|Verlauf löschen|Noch nichts kopiert|Keine zuletzt verwendeten Emojis",
      "it" to "Menu|Seleziona testo|Appunti|Impostazioni|Seleziona|Seleziona tutto|Copia|Taglia|Incolla|Cancella cronologia|Ancora nessun elemento copiato|Nessuna emoji recente",
      "nl" to "Menu|Tekst selecteren|Klembord|Instellingen|Selecteren|Alles selecteren|Kopiëren|Knippen|Plakken|Geschiedenis wissen|Nog niets gekopieerd|Geen recente emoji",
      "tl" to "Menu|Pumili ng teksto|Clipboard|Mga Setting|Pumili|Piliin lahat|Kopyahin|Gupitin|I-paste|Burahin ang history|Wala pang nakopya|Walang kamakailang emoji",
      "pl" to "Menu|Zaznacz tekst|Schowek|Ustawienia|Zaznacz|Zaznacz wszystko|Kopiuj|Wytnij|Wklej|Wyczyść historię|Nic jeszcze nie skopiowano|Brak ostatnich emoji",
      "tr" to "Menü|Metin seç|Pano|Ayarlar|Seç|Tümünü seç|Kopyala|Kes|Yapıştır|Geçmişi temizle|Henüz bir şey kopyalanmadı|Son kullanılan emoji yok")
    fun of(lang: String) = Strings(map[lang] ?: map.getValue("en"))
  }
}
