package code.name.monkey.retromusic

import androidx.room.Room
import androidx.work.WorkerParameters
import code.name.monkey.retromusic.auto.AutoMusicProvider
import code.name.monkey.retromusic.db.MIGRATION_23_24
import code.name.monkey.retromusic.db.MIGRATION_24_25
import code.name.monkey.retromusic.db.RetroDatabase
import code.name.monkey.retromusic.fragments.LibraryViewModel
import code.name.monkey.retromusic.fragments.albums.AlbumDetailsViewModel
import code.name.monkey.retromusic.fragments.artists.ArtistDetailsViewModel
import code.name.monkey.retromusic.fragments.genres.GenreDetailsViewModel
import code.name.monkey.retromusic.fragments.playlists.PlaylistDetailsViewModel
import code.name.monkey.retromusic.model.Genre
import code.name.monkey.retromusic.repository.*
import code.name.monkey.retromusic.audio.bitperfect.BitPerfectManager
import code.name.monkey.retromusic.audio.bitperfect.NativeAudioFormatResolver
import code.name.monkey.retromusic.lyrics.LyricsRemoteDataSource
import code.name.monkey.retromusic.lyrics.LocalLrcFinder
import code.name.monkey.retromusic.lyrics.LyricsRepository
import code.name.monkey.retromusic.lyrics.LyricsViewModel
import code.name.monkey.retromusic.lyrics.NoOpLyricsRemoteDataSource
import code.name.monkey.retromusic.lyrics.RealLyricsRepository
import code.name.monkey.retromusic.replaygain.FfmpegReplayGainAnalyzer
import code.name.monkey.retromusic.replaygain.LoudnormOutputParser
import code.name.monkey.retromusic.replaygain.RealReplayGainRepository
import code.name.monkey.retromusic.replaygain.ReplayGainRepository
import code.name.monkey.retromusic.replaygain.ReplayGainScheduler
import code.name.monkey.retromusic.replaygain.ReplayGainAnalyzeWorker
import code.name.monkey.retromusic.service.playback.AudioProcessingPolicy
import code.name.monkey.retromusic.service.playback.ExoPlayerFactory
import code.name.monkey.retromusic.util.color.DynamicAlbumColorController
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.androidx.workmanager.dsl.worker
import org.koin.dsl.bind
import org.koin.dsl.module

private val roomModule = module {

    single {
        Room.databaseBuilder(androidContext(), RetroDatabase::class.java, "playlist.db")
            .addMigrations(MIGRATION_23_24, MIGRATION_24_25)
            .build()
    }

    factory {
        get<RetroDatabase>().playlistDao()
    }

    factory {
        get<RetroDatabase>().playCountDao()
    }

    factory {
        get<RetroDatabase>().historyDao()
    }

    factory {
        get<RetroDatabase>().lyricsDao()
    }

    factory {
        get<RetroDatabase>().replayGainDao()
    }

    single {
        RealRoomRepository(get(), get(), get())
    } bind RoomRepository::class
}
private val autoModule = module {
    single {
        AutoMusicProvider(
            androidContext(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
}
private val mainModule = module {
    single {
        androidContext().contentResolver
    }
    single { LoudnormOutputParser() }
    single { FfmpegReplayGainAnalyzer(androidContext(), get()) }
    single { ReplayGainScheduler(androidContext()) }
    single { AudioProcessingPolicy() }
    single { ExoPlayerFactory(androidContext()) }
    single { NativeAudioFormatResolver(androidContext()) }
    single { BitPerfectManager(androidContext(), get()) }
    single { DynamicAlbumColorController() }
    single { LocalLrcFinder() }
    worker { (params: WorkerParameters) -> ReplayGainAnalyzeWorker(androidContext(), params) }
}
private val dataModule = module {
    single { RealReplayGainRepository(get()) } bind ReplayGainRepository::class
    single<LyricsRemoteDataSource> { NoOpLyricsRemoteDataSource }
    single { RealLyricsRepository(get(), get(), get()) } bind LyricsRepository::class
    single {
        RealRepository(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    } bind Repository::class

    single {
        RealSongRepository(get())
    } bind SongRepository::class

    single {
        RealGenreRepository(get(), get())
    } bind GenreRepository::class

    single {
        RealAlbumRepository(get())
    } bind AlbumRepository::class

    single {
        RealArtistRepository(get(), get())
    } bind ArtistRepository::class

    single {
        RealPlaylistRepository(get())
    } bind PlaylistRepository::class

    single {
        RealTopPlayedRepository(get(), get(), get(), get())
    } bind TopPlayedRepository::class

    single {
        RealLastAddedRepository(
            get(),
            get(),
            get()
        )
    } bind LastAddedRepository::class

    single {
        RealSearchRepository(
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
}

private val viewModules = module {

    viewModel {
        LyricsViewModel(get())
    }

    viewModel {
        LibraryViewModel(get())
    }

    viewModel { (albumId: Long) ->
        AlbumDetailsViewModel(
            get(),
            albumId
        )
    }

    viewModel { (artistId: Long?, artistName: String?) ->
        ArtistDetailsViewModel(
            get(),
            artistId,
            artistName
        )
    }

    viewModel { (playlistId: Long) ->
        PlaylistDetailsViewModel(
            get(),
            playlistId
        )
    }

    viewModel { (genre: Genre) ->
        GenreDetailsViewModel(
            get(),
            genre
        )
    }
}

val appModules = listOf(mainModule, dataModule, autoModule, viewModules, roomModule)
