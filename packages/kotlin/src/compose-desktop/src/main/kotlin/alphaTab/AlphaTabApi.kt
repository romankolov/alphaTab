package alphaTab

import alphaTab.platform.desktop.DesktopEnvironment
import alphaTab.platform.desktop.DesktopPlatformFacade
import alphaTab.platform.shim.PlatformBinding

/**
 * The alphaTab engine on the desktop without a window of its own: it loads, lays out, renders and plays scores, and
 * the alphaTab Compose control displays it.
 *
 * The engine outlives its hosts. Create it once per window and call [destroy] when it is no longer needed. Hosts
 * attach and detach as they come and go; while no host is attached the engine keeps playing and keeps the layout.
 *
 * @param settings The settings of the engine, available as [settings] afterwards. The default is
 *   [ControlDefaults.createSettings], the settings of the alphaTab controls: the player enabled, with cursors, seek
 *   by tap and playback range selection.
 * @since 1.11.0
 */
public class AlphaTabApi private constructor(
    private val facade: DesktopPlatformFacade<Settings>,
    settings: Settings
) : AlphaTabApiBase<Settings>(PlatformBinding(facade) { it }, settings) {
    public constructor(settings: Settings = ControlDefaults.createSettings()) : this(createFacade(), settings)

    private companion object {
        fun createFacade(): DesktopPlatformFacade<Settings> {
            DesktopEnvironment.initialize()
            return DesktopPlatformFacade()
        }
    }
}
