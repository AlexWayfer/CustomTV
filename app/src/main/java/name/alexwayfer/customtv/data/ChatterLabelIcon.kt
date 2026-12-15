package name.alexwayfer.customtv.data

internal const val FADED_CHATTER_LABEL_ALPHA = 0.6f

/** When and where a label was marked removed, with an optional reason. */
internal data class ChatterLabelRemovalInfo(
    val removedAtMillis: Long? = null,
    val comment: String = "",
    val channel: ChatterAssignmentChannel? = null,
)

/** Assignment-specific metadata on a [ChatterLabelIcon]. */
internal data class ChatterLabelAssignmentInfo(
    val assignedAtMillis: Long? = null,
    val comment: String = "",
    val channel: ChatterAssignmentChannel? = null,
    val faded: Boolean = false,
    val removal: ChatterLabelRemovalInfo? = null,
)

/** A Chatter Labels label; [assignedAtMillis] is when it was given to the chatter, if this is an assignment. */
class ChatterLabelIcon internal constructor(
    val id: String,
    val name: String,
    val image: ByteArray,
    internal val assignment: ChatterLabelAssignmentInfo,
    internal val script: String? = null,
) {
    constructor(
        id: String,
        name: String,
        image: ByteArray,
        assignedAtMillis: Long? = null,
        comment: String = "",
        channel: ChatterAssignmentChannel? = null,
    ) : this(
        id = id,
        name = name,
        image = image,
        assignment = ChatterLabelAssignmentInfo(assignedAtMillis, comment, channel),
        script = null,
    )

    val assignedAtMillis: Long? get() = assignment.assignedAtMillis
    val comment: String get() = assignment.comment
    val channel: ChatterAssignmentChannel? get() = assignment.channel
    val faded: Boolean get() = assignment.faded
    val removed: Boolean get() = assignment.removal != null
    val removedAtMillis: Long? get() = assignment.removal?.removedAtMillis
    val removedComment: String get() = assignment.removal?.comment.orEmpty()
    val removedChannel: ChatterAssignmentChannel? get() = assignment.removal?.channel
    val shownInChat: Boolean get() = !removed || faded

    internal fun withTemplate(image: ByteArray = this.image, script: String? = this.script): ChatterLabelIcon =
        ChatterLabelIcon(id, name, image, assignment, script)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatterLabelIcon) return false
        return id == other.id && name == other.name && image.contentEquals(other.image) &&
            assignment == other.assignment && script == other.script
    }

    override fun hashCode(): Int =
        (((31 * id.hashCode() + name.hashCode()) * 31 + image.contentHashCode()) * 31 +
            assignment.hashCode()) * 31 + script.hashCode()
}
