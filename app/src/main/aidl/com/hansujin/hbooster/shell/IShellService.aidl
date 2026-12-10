package com.hansujin.hbooster.shell;

import com.hansujin.hbooster.shell.ShellResult;

interface IShellService {
    /** Shizuku calls this transaction code when the user service should stop. */
    void destroy() = 16777114;

    /** Runs `sh -c cmd` as the Shizuku user (shell) and returns its output. */
    ShellResult exec(String cmd) = 1;
}
