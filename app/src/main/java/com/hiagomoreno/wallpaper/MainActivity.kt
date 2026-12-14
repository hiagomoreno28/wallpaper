package com.hiagomoreno.wallpaper

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.hiagomoreno.wallpaper.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs

    private val intervals = listOf(
        15L to "15 minutos",
        30L to "30 minutos",
        60L to "1 hora",
        180L to "3 horas",
        360L to "6 horas",
        720L to "12 horas",
        1440L to "1 dia",
    )

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onFolderPicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.intervalSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, intervals.map { it.second }
        )
        binding.intervalSpinner.setSelection(
            intervals.indexOfFirst { it.first == prefs.intervalMinutes }.coerceAtLeast(0)
        )

        when (prefs.target) {
            Prefs.Target.BOTH -> binding.targetBoth.isChecked = true
            Prefs.Target.HOME -> binding.targetHome.isChecked = true
            Prefs.Target.LOCK -> binding.targetLock.isChecked = true
        }
        binding.randomSwitch.isChecked = prefs.random

        binding.pickFolderButton.setOnClickListener { pickFolder.launch(prefs.folderUri) }
        binding.changeNowButton.setOnClickListener { saveSettings(); changeNow() }
        binding.toggleButton.setOnClickListener {
            if (prefs.enabled) stop() else start()
        }

        refreshUi()
    }

    private fun onFolderPicked(uri: Uri) {
        // Mantém a permissão de leitura da pasta mesmo após reiniciar o celular.
        prefs.folderUri?.let { old ->
            if (old != uri) runCatching {
                contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        prefs.folderUri = uri
        prefs.lastImage = null
        refreshUi()
    }

    private fun saveSettings() {
        prefs.intervalMinutes = intervals[binding.intervalSpinner.selectedItemPosition].first
        prefs.target = when (binding.targetGroup.checkedRadioButtonId) {
            R.id.targetHome -> Prefs.Target.HOME
            R.id.targetLock -> Prefs.Target.LOCK
            else -> Prefs.Target.BOTH
        }
        prefs.random = binding.randomSwitch.isChecked
    }

    private fun start() {
        if (prefs.folderUri == null) {
            toast(getString(R.string.pick_folder_first))
            return
        }
        saveSettings()
        prefs.enabled = true
        WallpaperWorker.schedule(this, prefs.intervalMinutes)
        changeNow()
        refreshUi()
    }

    private fun stop() {
        prefs.enabled = false
        WallpaperWorker.cancel(this)
        refreshUi()
    }

    private fun changeNow() {
        binding.changeNowButton.isEnabled = false
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) { WallpaperChanger.changeNow(applicationContext) }
            binding.changeNowButton.isEnabled = true
            when (outcome) {
                is WallpaperChanger.Outcome.Changed -> toast(getString(R.string.changed_to, outcome.name))
                is WallpaperChanger.Outcome.Failed -> toast(outcome.reason)
            }
        }
    }

    private fun refreshUi() {
        val folder = prefs.folderUri
        if (folder == null) {
            binding.folderText.text = getString(R.string.no_folder)
        } else {
            binding.folderText.text = DocumentFile.fromTreeUri(this, folder)?.name ?: folder.lastPathSegment
            lifecycleScope.launch {
                val count = withContext(Dispatchers.IO) {
                    runCatching { WallpaperChanger.listImages(applicationContext, folder).size }.getOrDefault(0)
                }
                binding.countText.text = getString(R.string.image_count, count)
            }
        }
        binding.toggleButton.text = getString(if (prefs.enabled) R.string.stop else R.string.start)
        binding.statusText.text = if (prefs.enabled) {
            getString(R.string.status_on, intervals.firstOrNull { it.first == prefs.intervalMinutes }?.second ?: "")
        } else {
            getString(R.string.status_off)
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
