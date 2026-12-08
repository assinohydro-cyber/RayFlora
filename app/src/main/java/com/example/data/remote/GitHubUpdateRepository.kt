package com.example.data.remote

import android.util.Log
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubTagDto(
    val name: String = ""
)

interface GitHubApiService {
    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: RayFlora-Android"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubReleaseDto

    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: RayFlora-Android"
    )
    @GET("repos/{owner}/{repo}/tags")
    suspend fun getTags(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 5
    ): List<GitHubTagDto>
}

data class GitHubReleaseInfo(
    val repoSlug: String,
    val latestVersionTag: String,
    val latestVersionClean: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val publishedDate: String?,
    val isNewerThanCurrent: Boolean
)

class GitHubUpdateRepository {
    private val service: GitHubApiService by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubApiService::class.java)
    }

    suspend fun checkLatestUpdate(
        rawRepoInput: String,
        currentVersionName: String
    ): Result<GitHubReleaseInfo> {
        val parsed = parseOwnerRepo(rawRepoInput)
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid GitHub repo like username/repo-name or its GitHub URL.")
            )
        val (owner, repo) = parsed
        val slug = "$owner/$repo"

        return try {
            val release = try {
                service.getLatestRelease(owner, repo)
            } catch (httpErr: HttpException) {
                if (httpErr.code() == 404) {
                    // Fallback to repository tags if only tags were pushed without a GitHub Release
                    val tags = service.getTags(owner, repo)
                    val topTag = tags.firstOrNull()
                        ?: return Result.failure(
                            IllegalStateException("Repository \"$slug\" was found or is private, and has no published GitHub releases or version tags yet.")
                        )
                    val cleanRemote = normalizeVersion(topTag.name)
                    val newer = isNewerVersion(topTag.name, currentVersionName)
                    return Result.success(
                        GitHubReleaseInfo(
                            repoSlug = slug,
                            latestVersionTag = topTag.name,
                            latestVersionClean = cleanRemote,
                            releaseTitle = "Tag ${topTag.name}",
                            releaseNotes = "Latest Git tag from github.com/$slug. Publish a GitHub Release with an APK asset for direct APK downloads.",
                            releasePageUrl = "https://github.com/$slug/releases",
                            apkDownloadUrl = null,
                            publishedDate = null,
                            isNewerThanCurrent = newer
                        )
                    )
                } else {
                    throw httpErr
                }
            }

            val apkAsset = release.assets.firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) && asset.browserDownloadUrl.isNotBlank()
            }
            val cleanRemote = normalizeVersion(release.tagName)
            val newer = !release.draft && isNewerVersion(release.tagName, currentVersionName)
            val fallbackUrl = release.htmlUrl.ifBlank { "https://github.com/$slug/releases/latest" }

            Result.success(
                GitHubReleaseInfo(
                    repoSlug = slug,
                    latestVersionTag = release.tagName,
                    latestVersionClean = cleanRemote,
                    releaseTitle = release.name?.takeIf { it.isNotBlank() } ?: "Release ${release.tagName}",
                    releaseNotes = release.body?.trim().orEmpty().ifBlank { "Update available on GitHub." },
                    releasePageUrl = fallbackUrl,
                    apkDownloadUrl = apkAsset?.browserDownloadUrl,
                    publishedDate = release.publishedAt?.take(10),
                    isNewerThanCurrent = newer
                )
            )
        } catch (e: HttpException) {
            Log.e("GitHubUpdateRepo", "GitHub HTTP ${e.code()} for $slug", e)
            val msg = when (e.code()) {
                404 -> "Could not find public releases for \"$slug\". Check spelling or publish a GitHub Release."
                403, 429 -> "GitHub API rate limit reached. Try again shortly."
                else -> "GitHub check failed (HTTP ${e.code()})."
            }
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Log.e("GitHubUpdateRepo", "Failed checking GitHub update for $slug", e)
            Result.failure(IllegalStateException("Could not reach GitHub. Check internet connection."))
        }
    }

    companion object {
        fun parseOwnerRepo(raw: String): Pair<String, String>? {
            var trimmed = raw.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .removeSuffix("/")
            if (trimmed.startsWith("www.github.com/", ignoreCase = true)) {
                trimmed = trimmed.substringAfter("www.github.com/")
            } else if (trimmed.startsWith("github.com/", ignoreCase = true)) {
                trimmed = trimmed.substringAfter("github.com/")
            }
            trimmed = trimmed.removeSuffix(".git")
            val parts = trimmed.split('/').filter { it.isNotBlank() }
            if (parts.size < 2) return null
            val owner = parts[0].trim()
            val repo = parts[1].trim()
            val validSlug = Regex("^[A-Za-z0-9_.-]+$")
            return if (validSlug.matches(owner) && validSlug.matches(repo)) owner to repo else null
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .trim()
        }

        fun isNewerVersion(remoteRaw: String, currentRaw: String): Boolean {
            val remoteNorm = normalizeVersion(remoteRaw)
            val currentNorm = normalizeVersion(currentRaw)
            val remoteMain = remoteNorm.substringBefore('-')
            val currentMain = currentNorm.substringBefore('-')

            val remoteNums = remoteMain.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val currentNums = currentMain.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteNums.size, currentNums.size)

            for (i in 0 until maxLen) {
                val r = remoteNums.getOrElse(i) { 0 }
                val c = currentNums.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }

            // Same numeric triplet: stable release beats pre-release suffix (e.g., 1.2.0 > 1.2.0-rc1)
            val remoteHasPre = '-' in remoteNorm
            val currentHasPre = '-' in currentNorm
            return !remoteHasPre && currentHasPre
        }
    }
}
