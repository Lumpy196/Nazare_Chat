package com.nazare.assistant.network

import com.google.gson.Gson
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.NetworkConstants.CONNECT_TIMEOUT_SECONDS
import com.nazare.assistant.network.NetworkConstants.ANTHROPIC_BASE_URL
import com.nazare.assistant.network.NetworkConstants.DEEPSEEK_BASE_URL
import com.nazare.assistant.network.NetworkConstants.ZHIPU_BASE_URL
import com.nazare.assistant.network.NetworkConstants.READ_TIMEOUT_SECONDS
import com.nazare.assistant.network.NetworkConstants.STREAMING_READ_TIMEOUT_SECONDS
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (com.nazare.assistant.network.BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            })
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    @Named("streaming")
    fun provideStreamingOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (com.nazare.assistant.network.BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            })
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(STREAMING_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideDeepSeekApiService(okHttpClient: OkHttpClient): DeepSeekApiService {
        return Retrofit.Builder()
            .baseUrl(DEEPSEEK_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DeepSeekApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideZhipuApiService(okHttpClient: OkHttpClient): ZhipuApiService {
        return Retrofit.Builder()
            .baseUrl(ZHIPU_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ZhipuApiService::class.java)
    }

    @Provides
    @IntoMap
    @ProviderKey(ProviderId.DEEPSEEK)
    fun bindDeepSeekProvider(adapter: DeepSeekProviderAdapter): ChatProvider = adapter

    @Provides
    @IntoMap
    @ProviderKey(ProviderId.ZHIPU)
    fun bindZhipuProvider(adapter: ZhipuProviderAdapter): ChatProvider = adapter

    @Provides
    @Singleton
    fun provideAnthropicApiService(okHttpClient: OkHttpClient): AnthropicApiService {
        return Retrofit.Builder()
            .baseUrl(ANTHROPIC_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AnthropicApiService::class.java)
    }

    @Provides
    @IntoMap
    @ProviderKey(ProviderId.CLAUDE)
    fun bindAnthropicProvider(adapter: AnthropicProviderAdapter): ChatProvider = adapter
}
