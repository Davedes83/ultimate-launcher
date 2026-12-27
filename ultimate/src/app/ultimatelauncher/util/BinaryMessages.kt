package app.ultimatelauncher.util

import com.google.protobuf.CodedInputStream
import com.google.protobuf.WireFormat

/** Reads the fields of a protobuf message that has no class. [readField] returns false for a field it doesn't know. */
internal fun CodedInputStream.readFields(readField: (Int) -> Boolean) {
    while (true) {
        val tag = readTag()
        if (tag == 0) return
        if (!readField(WireFormat.getTagFieldNumber(tag))) skipField(tag)
    }
}

/** Reads a message that is a field of another one. */
internal fun <T> CodedInputStream.readMessage(block: () -> T): T {
    val limit = pushLimit(readRawVarint32())
    return block().also { popLimit(limit) }
}
