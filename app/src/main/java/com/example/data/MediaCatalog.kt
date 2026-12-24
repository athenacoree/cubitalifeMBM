package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class YouTubeTrack(
  val id: String,
  val title: String,
  val artist: String,
) {
  val watchUrl: String get() = "https://www.youtube.com/watch?v=$id"
  val thumbnailUrl: String get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
}

@Immutable
data class ArtistPlaylist(
  val id: String,
  val name: String,
  val subtitle: String,
  val coverVideoId: String,
  val tracks: List<YouTubeTrack>,
) {
  val coverUrl: String get() = "https://i.ytimg.com/vi/$coverVideoId/hqdefault.jpg"
}

@Immutable
data class BookItem(
  val title: String,
  val author: String,
  val url: String,
)

object MediaCatalog {
  val omarCourtzPlaylist = ArtistPlaylist(
    id = "omar_courtz",
    name = "Omar Courtz",
    subtitle = "15 videos · Ousi",
    coverVideoId = "en6pByH9azE",
    tracks = listOf(
      YouTubeTrack("en6pByH9azE", "UNA NOTi", "Omar Courtz"),
      YouTubeTrack("Lu8u_SEjt1Y", "QUE VAS HACER HOY? (ft. De La Rose)", "Omar Courtz"),
      YouTubeTrack("SaVMFl6MGq8", "LUCES DE COLORES", "Omar Courtz"),
      YouTubeTrack("LI8c0xAVMhI", "HEAVY", "Omar Courtz"),
      YouTubeTrack("dI3oPkAQpug", "GODDESS", "Omar Courtz"),
      YouTubeTrack("JgSPEzFUZV4", "MUSA ELEVÁ", "Omar Courtz"),
      YouTubeTrack("HsWWUwoJUlA", "ALOCA-T", "Omar Courtz"),
      YouTubeTrack("_pok2ryhNaU", "DRIPPEO KBRON (ft. Dei V)", "Omar Courtz"),
      YouTubeTrack("GzU4jghW1Hg", "SEXPLAYLIST 1 (ft. Rauw Alejandro)", "Omar Courtz"),
      YouTubeTrack("GgAldliD73U", "SERIO CON ESE Q (ft. Anuel AA)", "Omar Courtz"),
      YouTubeTrack("9MvraXqKw8s", "2K16 (ft. Bryant Myers)", "Omar Courtz"),
      YouTubeTrack("eZni-tjFSxE", "Polvos Que No Se Olvidan", "Omar Courtz"),
      YouTubeTrack("mdPkCXzG8RQ", "Los Dueños de la Calle", "Omar Courtz"),
      YouTubeTrack("T-Tg1rhLOzw", "Lakenoshi", "Omar Courtz"),
      YouTubeTrack("nONFnjR5VFI", "WO OH OH (ft. ROA)", "Omar Courtz"),
    ),
  )

  val badBunnyPlaylist = ArtistPlaylist(
    id = "bad_bunny",
    name = "Bad Bunny",
    subtitle = "15 videos · Oficiales",
    coverVideoId = "Tw08lNebAjE",
    tracks = listOf(
      YouTubeTrack("Tw08lNebAjE", "DtMF", "Bad Bunny"),
      YouTubeTrack("KU5V5WZVcVE", "NUEVAYoL", "Bad Bunny"),
      YouTubeTrack("a1Femq4NPxs", "BAILE INoLVIDABLE", "Bad Bunny"),
      YouTubeTrack("aoXDGMZhdJk", "KETU TeCRÉ", "Bad Bunny"),
      YouTubeTrack("Cr8K88UcO0s", "Tití Me Preguntó", "Bad Bunny"),
      YouTubeTrack("SaGYMhApaH8", "Me Porto Bonito (ft. Chencho)", "Bad Bunny"),
      YouTubeTrack("4kBvyeUNVb8", "MONACO", "Bad Bunny"),
      YouTubeTrack("TmKh7lAwnBI", "DÁKITI (ft. Jhayco)", "Bad Bunny"),
      YouTubeTrack("doLMt10ytHY", "Yonaguni", "Bad Bunny"),
      YouTubeTrack("NBghhjuMNKM", "Moscow Mule", "Bad Bunny"),
      YouTubeTrack("7GDp7S1HgSk", "Ojitos Lindos (ft. Bomba Estéreo)", "Bad Bunny"),
      YouTubeTrack("ARWg160eaX4", "Neverita", "Bad Bunny"),
      YouTubeTrack("IxM-Repiyng", "Efecto", "Bad Bunny"),
      YouTubeTrack("OmiyTUk-tgQ", "WHERE SHE GOES", "Bad Bunny"),
      YouTubeTrack("7pynaH-PPCA", "Yo Visto Así", "Bad Bunny"),
    ),
  )

  val playlists: List<ArtistPlaylist> = listOf(omarCourtzPlaylist, badBunnyPlaylist)

  val freeBooks: List<BookItem> = listOf(
    BookItem("Versos Sencillos", "José Martí", "https://es.wikisource.org/wiki/Versos_sencillos"),
    BookItem("La Edad de Oro", "José Martí", "https://es.wikisource.org/wiki/La_Edad_de_Oro"),
    BookItem("Ismaelillo", "José Martí", "https://es.wikisource.org/wiki/Ismaelillo"),
    BookItem("Don Quijote", "Miguel de Cervantes", "https://es.wikisource.org/wiki/Don_Quijote_de_la_Mancha"),
    BookItem("El Lazarillo de Tormes", "Anónimo", "https://es.wikisource.org/wiki/Lazarillo_de_Tormes"),
    BookItem("Biblioteca Libre", "Project Gutenberg", "https://www.gutenberg.org/ebooks/search/?query=spanish"),
  )
}
