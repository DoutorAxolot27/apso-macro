/**
 * Windows Raw Input via JNA (Fase B).
 * <p>
 * {@link com.apso.macro.device.windows.RawInputMonitor} diz de qual aparelho veio cada evento e descarta
 * tudo que não for do MacroPad. Ele não usa RIDEV_NOLEGACY: as teclas continuam agindo no Windows (Raw
 * Input não bloqueia teclas). Sem drivers de interceptação.
 */
package com.apso.macro.device.windows;
