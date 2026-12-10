package com.hansujin.hbooster.shell;

import com.hansujin.hbooster.shell.ShellResult;

interface IShellService {
    /** Shizuku calls this transaction code when the user service should stop. */
    void destroy() = 16777114;

    /** Runs `sh -c cmd` as the Shizuku user (shell) and returns its output. */
    ShellResult exec(String cmd) = 1;

    /**
     * Watchdog: if the process owning [clientToken] dies (force-stop, crash, reinstall),
     * run [restoreCmd] from this process. Replaces any previous arm.
     */
    void armRestore(IBinder clientToken, String restoreCmd) = 2;

    /** Cancels the watchdog without running the restore command. */
    void disarmRestore() = 3;

    boolean isArmed() = 4;
}
