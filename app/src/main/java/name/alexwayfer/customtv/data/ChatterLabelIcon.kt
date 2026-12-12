package name.alexwayfer.customtv.data

/** Assignment-specific metadata on a [ChatterLabelIcon]. */
internal data class ChatterLabelAssignmentInfo(
    val assignedAtMillis: Long? = null,
    val comment: String = "",
    val channel: ChatterAssignmentChannel? = null,
)

/** A Chatter Labels label; [assignedAtMillis] is when it was given to the chatter, if this is an assignment. */
class ChatterLabelIcon private constructor(
    val id: String,
    val name: String,
    val image: ByteArray,
    private val assignment: ChatterLabelAssignmentInfo,
    internal val script: String?,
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
