package pt.mataventuras.app.speech

/** Reads lines aloud. Lines never pile up: a new one either interrupts or waits for one. */
interface Speaker {
    /** Says [text] now, over whatever was being said. */
    fun say(text: String)

    /** Says [text] after the line being said. */
    fun queue(text: String)

    /** Silence. */
    fun stop()
}
