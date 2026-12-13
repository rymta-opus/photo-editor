package com.example.photoeditor.model

class EditHistory(
    private val maxHistory: Int = 50
) {
    private val undoStack = mutableListOf<EditSnapshot>()
    private val redoStack = mutableListOf<EditSnapshot>()
    fun record(snapshot: EditSnapshot) {
        undoStack.add(snapshot)
        if (undoStack.size > maxHistory) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    fun undo(current: EditSnapshot): EditSnapshot? {
        if (undoStack.isEmpty()) return null
        redoStack.add(current)
        return undoStack.removeAt(undoStack.lastIndex)
    }

    fun redo(current: EditSnapshot): EditSnapshot? {
        if (redoStack.isEmpty()) return null
        undoStack.add(current)
        if (undoStack.size > maxHistory) {
            undoStack.removeAt(0)
        }
        return redoStack.removeAt(redoStack.lastIndex)
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()
    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
