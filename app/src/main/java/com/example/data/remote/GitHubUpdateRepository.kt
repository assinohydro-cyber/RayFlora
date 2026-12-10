package com.example.data.remote

import android.util.Log
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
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
        "User-Agent: RayFlora-Android",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<GitHubReleaseDto>

    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: RayFlora-Android",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/releases")
    suspend fun getReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 5
    ): Response<List<GitHubReleaseDto>>

    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: RayFlora-Android",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/tags")
    suspend fun getTags(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 5
    ): Response<List<GitHubTagDto>>
}

data class GitHubReleaseInfo(
    val repoSlug: String,
    val latestVersionTag: String,
    val latestVersionClean: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkAssetName: String? = null,
    val apkAssetSizeBytes: Long = 0L,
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
            val latestResp = service.getLatestRelease(owner, repo)
            if (latestResp.isSuccessful) {
                val release = latestResp.body()
                if (release != null) {
                    val info = release.toReleaseInfo(slug, currentVersionName)
                    if (!info.apkDownloadUrl.isNullOrBlank()) {
                        return Result.success(info)
                    }
                    // If latest release has no APK asset yet, inspect recent releases before falling back
                    val releasesResp = service.getReleases(owner, repo)
                    if (releasesResp.isSuccessful) {
                        val withApk = releasesResp.body().orEmpty()
                            .firstOrNull { !it.draft && it.assets.any { asset -> asset.name.endsWith(".apk", ignoreCase = true) } }
                        if (withApk != null) {
                            return Result.success(withApk.toReleaseInfo(slug, currentVersionName))
                        }
                    }
                    return Result.success(info)
                }
            }

            val latestCode = latestResp.code()
            if (latestCode == 404) {
                // Either no stable release published yet, or repo does not exist / is private
                val releasesResp = service.getReleases(owner, repo)
                if (releasesResp.isSuccessful) {
                    val publishedList = releasesResp.body().orEmpty().filter { !it.draft }
                    val publishedRelease = publishedList.firstOrNull {
                        it.assets.any { asset -> asset.name.endsWith(".apk", ignoreCase = true) }
                    } ?: publishedList.firstOrNull()
                    if (publishedRelease != null) {
                        return Result.success(publishedRelease.toReleaseInfo(slug, currentVersionName))
                    }
                }

                val tagsResp = service.getTags(owner, repo)
                if (tagsResp.isSuccessful) {
                    val topTag = tagsResp.body().orEmpty().firstOrNull()
                    if (topTag != null) {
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
                    }
                    // Public repo exists, just has 0 releases and 0 tags so far -> treat cleanly as current
                    return Result.success(
                        GitHubReleaseInfo(
                            repoSlug = slug,
                            latestVersionTag = "v${normalizeVersion(currentVersionName)}",
                            latestVersionClean = normalizeVersion(currentVersionName),
                            releaseTitle = "No Releases Published Yet",
                            releaseNotes = "Repository github.com/$slug has no published releases yet.",
                            releasePageUrl = "https://github.com/$slug/releases",
                            apkDownloadUrl = null,
                            publishedDate = null,
                            isNewerThanCurrent = false
                        )
                    )
                }

                val detailCode = tagsResp.code()
                Log.i("GitHubUpdateRepo", "No public releases or repo found yet for $slug (HTTP $detailCode)")
                return Result.failure(
                    IllegalStateException(
                        "No public release found at github.com/$slug yet. Make sure the repository is public and has a published GitHub Release."
                    )
                )
            }

            val msg = when (latestCode) {
                403, 429 -> "GitHub API rate limit reached. Try again shortly."
                else -> "GitHub check failed (HTTP $latestCode)."
            }
            Log.w("GitHubUpdateRepo", "GitHub check returned HTTP $latestCode for $slug")
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Log.w("GitHubUpdateRepo", "Could not reach GitHub for $slug: ${e.message}")
            Result.failure(IllegalStateException("Could not reach GitHub. Check internet connection."))
        }
    }

    private fun GitHubReleaseDto.toReleaseInfo(slug: String, currentVersionName: String): GitHubReleaseInfo {
        val apkAssets = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) && asset.browserDownloadUrl.isNotBlank()
        }
        val apkAsset = apkAssets.firstOrNull { !it.name.contains("debug", ignoreCase = true) }
            ?: apkAssets.firstOrNull()
        val cleanRemote = normalizeVersion(tagName)
        val newer = !draft && isNewerVersion(tagName, currentVersionName)
        val fallbackUrl = htmlUrl.ifBlank { "https://github.com/$slug/releases/latest" }
        return GitHubReleaseInfo(
            repoSlug = slug,
            latestVersionTag = tagName,
            latestVersionClean = cleanRemote,
            releaseTitle = name?.takeIf { it.isNotBlank() } ?: "Release $tagName",
            releaseNotes = body?.trim().orEmpty().ifBlank { "Update available on GitHub." },
            releasePageUrl = fallbackUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkAssetName = apkAsset?.name,
            apkAssetSizeBytes = apkAsset?.size ?: 0L,
            publishedDate = publishedAt?.take(10),
            isNewerThanCurrent = newer
        )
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
            val noBuildMeta = raw.trim().substringBefore('+').trim()
            val firstDigitIdx = noBuildMeta.indexOfFirst { it.isDigit() }
            return if (firstDigitIdx >= 0) {
                noBuildMeta.substring(firstDigitIdx).trim()
            } else {
                noBuildMeta.removePrefix("v").removePrefix("V").trim()
            }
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

        fun shouldAutoPushUpdate(
            release: GitHubReleaseInfo,
            dismissedTag: String,
            autoDownloadEnabled: Boolean,
            sessionSkippedTags: Set<String> = emptySet()
        ): Boolean {
            if (!release.isNewerThanCurrent) return false
            if (!autoDownloadEnabled) return false
            if (release.apkDownloadUrl.isNullOrBlank()) return false
            if (dismissedTag == release.latestVersionTag) return false
            if (release.latestVersionTag in sessionSkippedTags) return false
            return true
        }
    }
}
