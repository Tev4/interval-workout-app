package com.example.intervalworkoutapp.ui

import android.content.Context
import android.view.LayoutInflater
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.example.intervalworkoutapp.R
import com.example.intervalworkoutapp.databinding.DialogWorkoutNameBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Prompts for a workout name and only reports non-blank values. */
object WorkoutNameDialog {

    fun show(
        context: Context,
        @StringRes titleRes: Int,
        initialName: String?,
        @StringRes positiveRes: Int,
        onConfirm: (String) -> Unit
    ) {
        val binding = DialogWorkoutNameBinding.inflate(LayoutInflater.from(context))
        binding.nameField.setText(initialName.orEmpty())
        if (initialName != null) {
            binding.nameField.setSelection(binding.nameField.text?.length ?: 0)
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setView(binding.root)
            .setPositiveButton(positiveRes, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = binding.nameField.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    binding.nameFieldLayout.error = context.getString(R.string.workout_name_required)
                } else {
                    dialog.dismiss()
                    onConfirm(name)
                }
            }
        }
        dialog.show()
    }
}
