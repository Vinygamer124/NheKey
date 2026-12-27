package com.alex.nhekey

/** Keyboard panel texts, shown in the language being typed. */
class Strings(line: String) {
  private val t = line.split('|')
  val menu = t[0]; val select = t[1]; val clips = t[2]; val settings = t[3]; val mode = t[4]; val all = t[5]
  val copy = t[6]; val cut = t[7]; val paste = t[8]; val clear = t[9]; val noClips = t[10]; val noEmoji = t[11]

  companion object {
    private val map = mapOf(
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
