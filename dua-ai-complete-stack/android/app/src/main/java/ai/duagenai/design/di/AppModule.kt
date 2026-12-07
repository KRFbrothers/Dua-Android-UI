package ai.duagenai.design.di

import ai.duagenai.design.BuildConfig
import com.teamily.dua.data.repository.DuaChatRepository
import com.teamily.dua.data.repository.KtorDuaChatRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = KtorDuaChatRepository.defaultJson

    @Provides
    @Singleton
    fun provideDuaHttpClient(json: Json): HttpClient {
        return KtorDuaChatRepository.createDuaHttpClient(json)
    }

    @Provides
    @Singleton
    fun provideDuaChatRepository(
        httpClient: HttpClient,
        json: Json
    ): DuaChatRepository {
        return KtorDuaChatRepository(
            baseUrl = BuildConfig.DUA_BACKEND_URL,
            appCheckTokenProvider = { null },
            authTokenProvider = { null },
            json = json,
            client = httpClient
        )
    }
}
