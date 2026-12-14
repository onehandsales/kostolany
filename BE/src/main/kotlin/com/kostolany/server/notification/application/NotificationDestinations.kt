package com.kostolany.server.notification.application

import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.community.application.Discussions
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.library.application.Lists
import com.kostolany.server.reading.application.ReadingPresentation
import com.kostolany.server.reading.application.ReadingQueries
import org.springframework.stereotype.Component
import java.util.UUID

/** 현재 대상 확인과 행위자 표시를 같은 스냅샷에서 필요한 만큼만 배치 조회한다. */
@Component
internal class NotificationDestinations(
    private val profiles: PublicProfiles,
    private val reading: ReadingQueries,
    private val lists: Lists,
    private val discussions: Discussions,
    private val relationships: Relationships,
    private val media: ReadingPresentation,
) {
    /** 현재 대상의 제목이 있는 위치만 반환하고 응답 본문을 조회하지 않는다. */
    fun visible(actor: UUID, targets: Set<NotificationTarget>): Map<NotificationTarget, String> {
        val writers = targets.filterIsInstance<NotificationTarget.Resource>().filter { it.kind == "writer" }
        val stories = targets.filterIsInstance<NotificationTarget.Resource>().filter { it.kind == "story" }
        val publicLists = targets.filterIsInstance<NotificationTarget.ListTarget>()
        val replies = targets.filterIsInstance<NotificationTarget.Response>()
        val writerProfiles = profiles.read(writers.map { it.id }.toSet())
        val blocked = if (stories.isEmpty() && publicLists.isEmpty() && replies.isEmpty()) emptySet() else relationships.blocked(actor)
        val published = reading.accessibleDestinations((stories.map { it.id } + replies.map { it.storyId }).toSet(), blocked)
        val listRows = lists.publicDestinations(publicLists.map { it.id }.toSet())
        val ownerStories = published.values.filter { it.authorId == actor }.map { it.id }.toSet()
        val visibleReplies = discussions.visibleStoryResponses(replies.map { it.responseId }.toSet(), published.keys, ownerStories, blocked)
        return buildMap {
            for (target in writers) if (target.id in writerProfiles) put(target, "")
            for (target in stories) published[target.id]?.let { put(target, it.title) }
            for (target in publicLists) {
                val row = listRows[target.id] ?: continue
                val currentOwner = row.ownerUser?.let { NotificationOwner("writer", it) } ?: NotificationOwner("publication", checkNotNull(row.ownerPublication))
                if (row.ownerUser !in blocked && target.owner == currentOwner) put(target, row.name)
            }
            for (target in replies) if (visibleReplies[target.responseId] == target.storyId) put(target, published.getValue(target.storyId).title)
        }
    }

    /** 공개 사진과 배포 아바타가 함께 출력되지 않도록 현재 프로필을 투영한다. */
    fun actors(ids: Set<UUID>): Map<UUID, NotificationActor> = profiles.read(ids).mapValues { (id, profile) ->
        val bundle = if (profile.photoAssetId == null) profile.metadata.path("reference").path("avatarBundleKey").textValue() else null
        media.bundle(bundle)
        NotificationActor(id, profile.name, profile.photoAssetId, bundle)
    }
}
