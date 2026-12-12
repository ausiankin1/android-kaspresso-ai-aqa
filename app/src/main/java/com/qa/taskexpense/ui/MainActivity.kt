package com.qa.taskexpense.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.qa.taskexpense.AppConfig
import com.qa.taskexpense.R
import com.qa.taskexpense.data.ApiClient
import com.qa.taskexpense.data.Repository
import com.qa.taskexpense.data.SyncResult
import com.qa.taskexpense.data.Validators
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var etTitle: EditText
    private lateinit var tvTaskError: TextView
    private lateinit var tvTaskCount: TextView
    private lateinit var tvExpenseCount: TextView
    private lateinit var tvExpenseTotal: TextView
    private lateinit var tvSync: TextView
    private lateinit var tvTip: TextView
    private lateinit var adapter: TaskAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etTitle = findViewById(R.id.etTaskTitle)
        tvTaskError = findViewById(R.id.tvTaskError)
        tvTaskCount = findViewById(R.id.tvTaskCount)
        tvExpenseCount = findViewById(R.id.tvExpenseCount)
        tvExpenseTotal = findViewById(R.id.tvExpenseTotal)
        tvSync = findViewById(R.id.tvSyncStatus)
        tvTip = findViewById(R.id.tvTip)

        adapter = TaskAdapter(
            onToggle = { Repository.toggleTask(it.id); render() },
            onDelete = { Repository.deleteTask(it.id); render() },
        )
        findViewById<RecyclerView>(R.id.rvTasks).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }

        findViewById<Button>(R.id.btnAddTask).setOnClickListener { addTask() }
        findViewById<Button>(R.id.btnAddExpense).setOnClickListener {
            startActivity(Intent(this, ExpenseActivity::class.java))
        }
        findViewById<Button>(R.id.btnSync).setOnClickListener { sync() }

        // Баннер с плавающей задержкой — первопричина демонстрационного flaky-теста.
        main.postDelayed({ tvTip.visibility = View.VISIBLE }, AppConfig.tipDelayMs())
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        io.shutdownNow()
        super.onDestroy()
    }

    private fun addTask() {
        val title = etTitle.text.toString()
        val error = Validators.taskTitleError(title)
        if (error != null) {
            tvTaskError.text = error
            tvTaskError.visibility = View.VISIBLE
            return
        }
        tvTaskError.visibility = View.GONE
        Repository.addTask(title)
        etTitle.text.clear()
        render()
    }

    private fun sync() {
        tvSync.text = "Syncing…"
        io.execute {
            val result = ApiClient.fetchTasks()
            main.post {
                if (isDestroyed) return@post
                tvSync.text = when (result) {
                    is SyncResult.Success -> {
                        val added = Repository.importTasks(result.titles)
                        render()
                        "Synced $added tasks"
                    }
                    is SyncResult.Failure -> result.message
                }
            }
        }
    }

    private fun render() {
        val tasks = Repository.tasks()
        adapter.submit(tasks)
        tvTaskCount.text = "Tasks: ${tasks.size} (${tasks.count { it.done }} done)"
        tvExpenseCount.text = "Expenses: ${Repository.expenses().size}"
        tvExpenseTotal.text = String.format(Locale.US, "Total: $%.2f", Repository.totalExpenses())
    }
}
