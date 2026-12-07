package com.playstamp.rootinstaller.shizuku;

import android.os.ParcelFileDescriptor;

/**
 * Interface exposed by the Shizuku UserService. It runs inside the shell (adb) process,
 * so commands executed through it run with shell privileges.
 */
interface IShellService {
    /** Reserved transaction code used by Shizuku to destroy the service. */
    void destroy() = 16777114;

    /** Runs `sh -c command`. Returns "<exitCode>\n<combined output>". */
    String exec(String command) = 1;

    /** Streams [source] into [destPath]. Returns "<exitCode>\n<message>". */
    String copyToDevice(in ParcelFileDescriptor source, String destPath) = 2;
}
