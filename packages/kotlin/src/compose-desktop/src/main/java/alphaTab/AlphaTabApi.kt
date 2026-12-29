package alphaTab

import alphaTab.platform.desktop.DesktopEnvironment
import alphaTab.platform.desktop.DesktopPlatformFacade
import alphaTab.platform.shim.PlatformBinding

/**
 * The alphaTab engine on the desktop without a window of its own: it loads, lays out, renders and
 * plays scores, and the alphaTab desktop control displays it.
 *
 * The engine outlives its hosts: hosts attach and detach as they come and go, and while no host is
 * attached the engine keeps playing and keeps the layout. Call [destroy] when the engine is no
 * longer needed, e.g. when its window closes. The Compose control `rememberAlphaTabComposeState`
 * does this for the engine it creates.
 *
 * @param settings The settings of the engine. The default is [ControlDefaults.createSettings], the
 *   settings of the alphaTab controls: the player enabled, with cursors, seek by tap and playback
 *   range selection.
 * @since 1.11.0
 */
public class AlphaTabApi private constructor(
    facade: DesktopPlatformFacade<Settings>,
    settings: Settings
) : AlphaTabApiBase<Settings>(PlatformBinding(facade) { it }, settings) {
    public constructor(settings: Settings = ControlDefaults.createSettings()) :
        this(createFacade(), settings)

    private companion object {
        fun createFacade(): DesktopPlatformFacade<Settings> {
            DesktopEnvironment.initialize()
            return DesktopPlatformFacade()
        }
    }
}
