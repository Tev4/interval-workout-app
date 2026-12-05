package com.example.intervalworkoutapp.edit

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.R
import com.example.intervalworkoutapp.databinding.ItemIntervalBinding
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.util.TimeFormat

class IntervalAdapter(private val listener: Listener) :
    RecyclerView.Adapter<IntervalAdapter.Holder>() {

    interface Listener {
        fun onMove(from: Int, to: Int)
        fun onAddInterval(index: Int, above: Boolean)
        fun onDuplicateValues(index: Int)
        fun onDeleteInterval(index: Int)
        fun onTypeClicked(index: Int, anchor: View)
        fun onDurationChanged(index: Int, seconds: Int)
        fun onDescriptionChanged(index: Int, description: String)
    }

    private val items = mutableListOf<Interval>()

    fun submit(intervals: List<Interval>) {
        items.clear()
        items.addAll(intervals)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemIntervalBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position], position, items.size)
    }

    inner class Holder(private val binding: ItemIntervalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var suppressDescriptionCallback = false

        private val descriptionWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (suppressDescriptionCallback) return
                val position = bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                listener.onDescriptionChanged(position, s?.toString().orEmpty())
            }
        }

        init {
            binding.description.addTextChangedListener(descriptionWatcher)
        }

        fun bind(interval: Interval, position: Int, count: Int) {
            val context = binding.root.context
            binding.typeBadge.text = context.getString(interval.type.labelRes)
            binding.typeBadge.backgroundTintList =
                ContextCompat.getColorStateList(context, interval.type.colorRes)
            binding.durationText.text = TimeFormat.seconds(interval.durationSeconds)

            suppressDescriptionCallback = true
            if (binding.description.text?.toString() != interval.description) {
                binding.description.setText(interval.description)
            }
            suppressDescriptionCallback = false

            val canMoveUp = position > 0
            binding.moveUpButton.isEnabled = canMoveUp
            binding.moveUpButton.alpha = if (canMoveUp) 1f else 0.38f
            val canMoveDown = position < count - 1
            binding.moveDownButton.isEnabled = canMoveDown
            binding.moveDownButton.alpha = if (canMoveDown) 1f else 0.38f

            binding.moveUpButton.setOnClickListener { listener.onMove(position, position - 1) }
            binding.moveDownButton.setOnClickListener { listener.onMove(position, position + 1) }
            binding.typeBadge.setOnClickListener { listener.onTypeClicked(position, it) }
            binding.decreaseButton.setOnClickListener {
                listener.onDurationChanged(position, interval.durationSeconds - 1)
            }
            binding.increaseButton.setOnClickListener {
                listener.onDurationChanged(position, interval.durationSeconds + 1)
            }
            binding.intervalMenuButton.setOnClickListener { showMenu(it, position) }
        }

        private fun showMenu(anchor: View, position: Int) {
            val popup = PopupMenu(anchor.context, anchor)
            popup.menuInflater.inflate(R.menu.menu_interval_item, popup.menu)
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_new_above -> {
                        listener.onAddInterval(position, true)
                        true
                    }

                    R.id.action_new_below -> {
                        listener.onAddInterval(position, false)
                        true
                    }

                    R.id.action_duplicate_values -> {
                        listener.onDuplicateValues(position)
                        true
                    }

                    R.id.action_delete_interval -> {
                        listener.onDeleteInterval(position)
                        true
                    }

                    else -> false
                }
            }
            popup.show()
        }
    }
}
