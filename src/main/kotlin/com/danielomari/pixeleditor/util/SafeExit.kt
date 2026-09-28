package com.danielomari.pixeleditor.util

import com.danielomari.pixeleditor.commands.CommandManager
import com.danielomari.pixeleditor.ui.CanvasPanel
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import javax.swing.JOptionPane
import kotlin.system.exitProcess

/**
 * Exit / discard guard used by the Exit button, Ctrl+Q, the window's close
 * button, New File and Open Project.
 *
 * With no unsaved changes it simply proceeds. Otherwise it offers
 * Save / Don't Save / Cancel, and never proceeds if the save was cancelled or
 * failed, so work can't be lost by accident.
 *
 * (Kotlin: called from Java as `new SafeExit()` or `SafeExit.requestExit()`.)
 */
class SafeExit : ActionListener {

    override fun actionPerformed(e: ActionEvent) {
        requestExit()
    }

    companion object {
        /** Quit, unless the user cancels at the unsaved-changes prompt. */
        @JvmStatic
        fun requestExit() {
            if (confirmDiscardOrSave("Save your changes before exiting?")) {
                exitProcess(0)
            }
        }

        /**
         * True when it's safe to throw the current document away: nothing is
         * unsaved, the user saved successfully, or chose not to save.
         */
        @JvmStatic
        fun confirmDiscardOrSave(question: String): Boolean {
            if (!CommandManager.getInstance().isDirty) return true
            val options = arrayOf("Save", "Don't Save", "Cancel")
            val choice = JOptionPane.showOptionDialog(
                CanvasPanel.getInstance(),
                question,
                "Unsaved changes",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[0],
            )
            return when (choice) {
                0 -> FileActions.save()   // proceed only if the save worked
                1 -> true
                else -> false             // Cancel or closed the dialog
            }
        }
    }
}
