package com.hansujin.hbooster.shell

import android.os.Parcel
import android.os.Parcelable

/** Result of a shell command. exitCode < 0 means the command could not be run at all. */
data class ShellResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
) : Parcelable {

    val isSuccess: Boolean get() = exitCode == 0

    private constructor(parcel: Parcel) : this(
        parcel.readString().orEmpty(),
        parcel.readString().orEmpty(),
        parcel.readInt(),
    )

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(stdout)
        dest.writeString(stderr)
        dest.writeInt(exitCode)
    }

    override fun describeContents(): Int = 0

    companion object {
        const val EXIT_NOT_READY = -1
        const val EXIT_ERROR = -2
        const val EXIT_TIMEOUT = -3

        fun error(message: String, exitCode: Int = EXIT_ERROR) = ShellResult("", message, exitCode)

        @JvmField
        val CREATOR = object : Parcelable.Creator<ShellResult> {
            override fun createFromParcel(source: Parcel) = ShellResult(source)
            override fun newArray(size: Int) = arrayOfNulls<ShellResult>(size)
        }
    }
}
