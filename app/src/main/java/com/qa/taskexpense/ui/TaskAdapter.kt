package com.qa.taskexpense.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.qa.taskexpense.R
import com.qa.taskexpense.data.Task

class TaskAdapter(
    private val onToggle: (Task) -> Unit,
    private val onDelete: (Task) -> Unit,
) : RecyclerView.Adapter<TaskAdapter.Holder>() {

    private var items: List<Task> = emptyList()

    fun submit(newItems: List<Task>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val task = items[position]
        holder.title.text = task.title
        holder.status.text = if (task.done) "Done" else "Open"
        holder.toggle.setOnClickListener { onToggle(task) }
        holder.delete.setOnClickListener { onDelete(task) }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvItemTitle)
        val status: TextView = view.findViewById(R.id.tvItemStatus)
        val toggle: Button = view.findViewById(R.id.btnToggle)
        val delete: Button = view.findViewById(R.id.btnDelete)
    }
}
