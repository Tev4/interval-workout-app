package com.example.intervalworkoutapp.edit

import android.content.Context
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import com.example.intervalworkoutapp.R
import com.example.intervalworkoutapp.databinding.DialogDuplicateValuesBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Asks which values to copy (duration and/or description) and where to copy them
 * (intervals of the same type, or every interval).
 */
object DuplicateValuesDialog {

    fun show(
        context: Context,
        onApply: (copyDuration: Boolean, copyDescription: Boolean, allIntervals: Boolean) -> Unit
    ) {
        val binding = DialogDuplicateValuesBinding.inflate(LayoutInflater.from(context))
        binding.targetSameType.isChecked = true

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.duplicate_values)
            .setView(binding.root)
            .setPositiveButton(R.string.apply, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            val applyButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val updateEnabled = {
                applyButton.isEnabled =
                    binding.copyDuration.isChecked || binding.copyDescription.isChecked
            }
            binding.copyDuration.setOnCheckedChangeListener { _, _ -> updateEnabled() }
            binding.copyDescription.setOnCheckedChangeListener { _, _ -> updateEnabled() }
            updateEnabled()

            applyButton.setOnClickListener {
                val copyDuration = binding.copyDuration.isChecked
                val copyDescription = binding.copyDescription.isChecked
                val allIntervals = binding.targetAll.isChecked
                dialog.dismiss()
                onApply(copyDuration, copyDescription, allIntervals)
            }
        }
        dialog.show()
    }
}
