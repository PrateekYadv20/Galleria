package com.prateek.galleria

import com.prateek.galleria.data.model.Media

private const val DAY = 24L * 60 * 60 * 1000

fun media(
    id: Long,
    name: String,
    bucket: String = "Camera",
    bucketId: Long = bucket.hashCode().toLong(),
    mime: String = "image/jpeg",
    daysAgo: Int = 0,
    now: Long = 1_760_000_000_000L,
) = Media(
    id = id,
    name = name,
    bucketId = bucketId,
    bucketName = bucket,
    relativePath = "DCIM/$bucket/",
    mimeType = mime,
    size = 1000,
    dateTaken = now - daysAgo * DAY,
    dateModified = now - daysAgo * DAY,
    width = 100,
    height = 100,
    durationMs = 0,
    isFavorite = false,
)
