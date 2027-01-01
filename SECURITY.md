# Security

Report a vulnerability through GitHub private vulnerability reporting on this repository ("Report a vulnerability" in the Security tab). Please do not open a public issue. Only the latest version on `main` gets fixes.

The player (`:app`) has no network permission.

The watchdog (`:canh`) only works on a device whose adb daemon listens on TCP port 5555 and accepts connections without a key. On such a device, anyone who can reach that port controls the whole device. Install `:canh` only if the device already runs that way, and keep port 5555 closed to every network you do not trust. Do not open the port just to use the watchdog.
