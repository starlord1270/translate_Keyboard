// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import helium314.keyboard.dictionarypack.DictionaryPackConstants
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.FileUtils
import helium314.keyboard.latin.database.Database
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.ExecutorUtils
import helium314.keyboard.latin.utils.LayoutUtilsCustom
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.protectedPrefs
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.dialogs.InfoDialog
import helium314.keyboard.settings.filePicker
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import androidx.core.content.edit
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.transferOldPinnedClips

@Composable
fun BackupFolderPreference(setting: Setting) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    if ((prefVersion ?: 0) < 0)
        Log.v("irrelevant", "stupid way to trigger recomposition on preference change")

    var showFolderOptionsDialog by rememberSaveable { mutableStateOf(false) }
    val folderPicker = rememberBackupFolderPicker { treeUri ->
        Toast.makeText(
            ctx,
            ctx.getString(R.string.backup_folder_selected, formatBackupFolderLabel(treeUri)),
            Toast.LENGTH_SHORT
        ).show()
    }
    val currentUri = getConfiguredBackupFolderUri(ctx)
    val description = currentUri?.let {
        stringResource(R.string.backup_folder_current, formatBackupFolderLabel(it))
    } ?: stringResource(R.string.backup_folder_ask_every_time)

    Preference(
        name = setting.title,
        description = description,
        onClick = {
            if (currentUri == null) {
                folderPicker.launch(null)
            } else {
                showFolderOptionsDialog = true
            }
        }
    )

    if (showFolderOptionsDialog) {
        ConfirmationDialog(
            onDismissRequest = { showFolderOptionsDialog = false },
            title = { Text(setting.title) },
            content = {
                Text(stringResource(R.string.backup_folder_current, currentUri?.let(::formatBackupFolderLabel).orEmpty()))
            },
            confirmButtonText = stringResource(R.string.backup_change_folder),
            neutralButtonText = stringResource(R.string.backup_clear_folder),
            onNeutral = {
                prefs.edit { remove(Settings.PREF_BACKUP_FOLDER_URI) }
                (ctx.getActivity() as? SettingsActivity)?.prefChanged()
                showFolderOptionsDialog = false
            },
            onConfirmed = {
                showFolderOptionsDialog = false
                folderPicker.launch(currentUri)
            }
        )
    }
}

@Composable
fun BackupRestorePreference(setting: Setting) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    if ((prefVersion ?: 0) < 0)
        Log.v("irrelevant", "stupid way to trigger recomposition on preference change")

    var error: String? by rememberSaveable { mutableStateOf(null) }
    val backupLauncher = backupLauncher { error = it }
    val restoreLauncher = restoreLauncher { error = it }
    val folderUri = getConfiguredBackupFolderUri(ctx)
    val folderLabel = folderUri?.let(::formatBackupFolderLabel)
    val summary = folderLabel?.let { stringResource(R.string.backup_folder_current, it) }

    Preference(
        name = setting.title,
        description = summary,
        onClick = { showDialog = true }
    )
    if (showDialog) {
        ConfirmationDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            content = {
                val baseMsg = stringResource(R.string.backup_restore_message)
                val folderLine = folderLabel?.let {
                    "\n\n" + stringResource(R.string.backup_folder_current, it)
                }.orEmpty()
                Text(baseMsg + folderLine)
            },
            confirmButtonText = stringResource(R.string.button_backup),
            neutralButtonText = stringResource(R.string.button_restore),
            onNeutral = {
                showDialog = false
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/zip")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && folderUri != null) {
                    runCatching {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(
                            folderUri,
                            DocumentsContract.getTreeDocumentId(folderUri)
                        )
                        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, docUri)
                    }
                }
                restoreLauncher.launch(intent)
            },
            onConfirmed = {
                showDialog = false
                val dateTime = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Calendar.getInstance().time)
                val fileName = ctx.getString(R.string.english_ime_name)
                    .replace(" ", "_") + "_backup_$dateTime.zip"
                if (folderUri != null) {
                    saveBackupToConfiguredFolder(
                        ctx = ctx,
                        treeUri = folderUri,
                        fileName = fileName,
                        onSuccess = {
                            Toast.makeText(
                                ctx,
                                ctx.getString(R.string.backup_saved_in_folder, folderLabel ?: ""),
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onPermissionInvalid = {
                            ctx.prefs().edit { remove(Settings.PREF_BACKUP_FOLDER_URI) }
                            (ctx.getActivity() as? SettingsActivity)?.prefChanged()
                            launchCreateBackupPicker(fileName, backupLauncher)
                        },
                        onError = { error = it }
                    )
                } else {
                    launchCreateBackupPicker(fileName, backupLauncher)
                }
            }
        )
    }
    if (error != null) {
        InfoDialog(
            if (error!!.startsWith("b"))
                stringResource(R.string.backup_error, error!!.drop(1))
            else stringResource(R.string.restore_error, error!!.drop(1))
        ) { error = null }
    }
}

private fun launchCreateBackupPicker(
    fileName: String,
    backupLauncher: ManagedActivityResultLauncher<Intent, ActivityResult>,
) {
    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .putExtra(Intent.EXTRA_TITLE, fileName)
        .setType("application/zip")
    backupLauncher.launch(intent)
}

@Composable
private fun rememberBackupFolderPicker(
    onSelected: (Uri) -> Unit,
): ManagedActivityResultLauncher<Uri?, Uri?> {
    val ctx = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { ctx.contentResolver.takePersistableUriPermission(treeUri, flags) }
        ctx.prefs().edit { putString(Settings.PREF_BACKUP_FOLDER_URI, treeUri.toString()) }
        (ctx.getActivity() as? SettingsActivity)?.prefChanged()
        onSelected(treeUri)
    }
}

private fun getConfiguredBackupFolderUri(ctx: Context): Uri? {
    val saved = ctx.prefs().getString(Settings.PREF_BACKUP_FOLDER_URI, null) ?: return null
    val uri = runCatching { saved.toUri() }.getOrNull() ?: return null
    val hasGrant = ctx.contentResolver.persistedUriPermissions.any {
        it.uri == uri && it.isWritePermission
    }
    return if (hasGrant) uri else null
}

private fun formatBackupFolderLabel(uri: Uri): String {
    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
    val raw = docId ?: uri.lastPathSegment ?: uri.toString()
    return raw.substringAfter(':', raw).ifBlank { uri.toString() }
}

private fun saveBackupToConfiguredFolder(
    ctx: Context,
    treeUri: Uri,
    fileName: String,
    onSuccess: () -> Unit,
    onPermissionInvalid: () -> Unit,
    onError: (String) -> Unit,
) {
    val mainHandler = Handler(Looper.getMainLooper())
    ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD).execute {
        val docUri = try {
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            DocumentsContract.createDocument(ctx.contentResolver, parentDocUri, "application/zip", fileName)
        } catch (_: SecurityException) {
            mainHandler.post { onPermissionInvalid() }
            return@execute
        } catch (t: Throwable) {
            Log.w("AdvancedScreen", "error creating backup file in folder", t)
            mainHandler.post { onError("b" + t.message) }
            return@execute
        }
        if (docUri == null) {
            mainHandler.post { onPermissionInvalid() }
            return@execute
        }
        try {
            writeBackupToUriSync(ctx, docUri)
            mainHandler.post { onSuccess() }
        } catch (t: Throwable) {
            Log.w("AdvancedScreen", "error during backup", t)
            mainHandler.post { onError("b" + t.message) }
        }
    }
}

@Composable
private fun backupLauncher(onError: (String) -> Unit): ManagedActivityResultLauncher<Intent, ActivityResult> {
    val ctx = LocalContext.current
    return filePicker { uri ->
        val wait = CountDownLatch(1)
        ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD).execute {
            try {
                writeBackupToUriSync(ctx, uri)
            } catch (t: Throwable) {
                onError("b" + t.message)
                Log.w("AdvancedScreen", "error during backup", t)
            } finally {
                wait.countDown()
            }
        }
        wait.await()
    }
}

private fun writeBackupToUriSync(ctx: Context, uri: Uri) {
    // zip all files matching the backup patterns
    // essentially this is the typed words information, and user-added dictionaries
    val filesDir = ctx.filesDir ?: return
    val filesPath = filesDir.path + File.separator
    val files = mutableListOf<File>()
    filesDir.walk().forEach { file ->
        val path = file.path.replace(filesPath, "")
        if (file.isFile && backupFilePatterns.any { path.matches(it) })
            files.add(file)
    }
    val protectedFilesDir = DeviceProtectedUtils.getFilesDir(ctx)
    val protectedFilesPath = protectedFilesDir.path + File.separator
    val protectedFiles = mutableListOf<File>()
    protectedFilesDir.walk().forEach { file ->
        val path = file.path.replace(protectedFilesPath, "")
        if (file.isFile && backupFilePatterns.any { path.matches(it) })
            protectedFiles.add(file)
    }
    val resolver = ctx.getActivity()?.contentResolver ?: ctx.contentResolver
    resolver.openOutputStream(uri)?.use { os ->
        val zipStream = ZipOutputStream(os)
        files.forEach {
            val fileStream = FileInputStream(it).buffered()
            zipStream.putNextEntry(ZipEntry(it.path.replace(filesPath, "")))
            fileStream.copyTo(zipStream, 1024)
            fileStream.close()
            zipStream.closeEntry()
        }
        protectedFiles.forEach {
            val fileStream = FileInputStream(it).buffered()
            zipStream.putNextEntry(ZipEntry(it.path.replace(protectedFilesDir.path, "unprotected")))
            fileStream.copyTo(zipStream, 1024)
            fileStream.close()
            zipStream.closeEntry()
        }
        val dbFile = ctx.getDatabasePath(Database.NAME)
        if (dbFile.exists()) {
            val fileStream = FileInputStream(dbFile).buffered()
            zipStream.putNextEntry(ZipEntry(Database.NAME))
            fileStream.copyTo(zipStream, 1024)
            fileStream.close()
            zipStream.closeEntry()
        }
        zipStream.putNextEntry(ZipEntry(PREFS_FILE_NAME))
        settingsToJsonStream(ctx.prefs().all, zipStream)
        zipStream.closeEntry()
        zipStream.putNextEntry(ZipEntry(PROTECTED_PREFS_FILE_NAME))
        settingsToJsonStream(ctx.protectedPrefs().all, zipStream)
        zipStream.closeEntry()
        zipStream.close()
    } ?: throw IllegalStateException("Could not open output stream for backup")
}

@Composable
private fun restoreLauncher(onError: (String) -> Unit): ManagedActivityResultLauncher<Intent, ActivityResult> {
    val ctx = LocalContext.current
    return filePicker { uri ->
        val wait = CountDownLatch(1)
        ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD).execute {
            val restoredDb = ctx.getDatabasePath(Database.NAME + "_restored")
            val oldPrefs = ctx.prefs().all.toMap()
            val oldProtectedPrefs = ctx.protectedPrefs().all.toMap()
            val filesDir = ctx.filesDir!!
            val deviceProtectedFilesDir = DeviceProtectedUtils.getFilesDir(ctx)
            val filesDir2 = File(filesDir.absolutePath + "2")
            val deviceProtectedFilesDir2 = File(deviceProtectedFilesDir.absolutePath + "2")
            filesDir.renameTo(filesDir2)
            deviceProtectedFilesDir2.renameTo(deviceProtectedFilesDir2)
            try {
                var anyMatch = false
                ctx.getActivity()?.contentResolver?.openInputStream(uri)?.use { inputStream ->
                    ZipInputStream(inputStream).use { zip ->
                        var entry: ZipEntry? = zip.nextEntry
                        LayoutUtilsCustom.onLayoutFileChanged()
                        Settings.getInstance().stopListener()
                        while (entry != null) {
                            if (entry.name.startsWith("unprotected${File.separator}")) {
                                val adjustedName = entry.name.substringAfter("unprotected${File.separator}")
                                if (backupFilePatterns.any { adjustedName.matches(it) }) {
                                    if (!restoreEntryToDir(zip, deviceProtectedFilesDir, adjustedName)) {
                                        Log.w("AdvancedScreen", "skipping unsafe backup entry $adjustedName")
                                    }
                                }
                                anyMatch = true
                            } else if (backupFilePatterns.any { entry.name.matches(it) }) {
                                if (!restoreEntryToDir(zip, filesDir, entry.name)) {
                                    Log.w("AdvancedScreen", "skipping unsafe backup entry ${entry.name}")
                                }
                                anyMatch = true
                            } else if (entry.name == Database.NAME) {
                                anyMatch = true
                                FileUtils.copyStreamToNewFile(zip, restoredDb)
                            } else if (entry.name == PREFS_FILE_NAME) {
                                val prefLines = String(zip.readBytes()).split("\n")
                                val prefs = ctx.prefs()
                                prefs.edit { clear() }
                                anyMatch = true
                                readJsonLinesToSettings(prefLines, prefs)
                            } else if (entry.name == PROTECTED_PREFS_FILE_NAME) {
                                val prefLines = String(zip.readBytes()).split("\n")
                                val protectedPrefs = ctx.protectedPrefs()
                                protectedPrefs.edit { clear() }
                                readJsonLinesToSettings(prefLines, protectedPrefs)
                                anyMatch = true
                            }
                            zip.closeEntry()
                            entry = zip.nextEntry
                        }
                    }
                }
                if (!anyMatch)
                    throw Exception("nothing to restore in the given file")

                Database.copyFromDb(restoredDb, ctx)
                filesDir2.deleteRecursively()
                deviceProtectedFilesDir2.deleteRecursively()
                if (Looper.myLooper() == null)
                    Looper.prepare()
                Toast.makeText(ctx, ctx.getString(R.string.backup_restored), Toast.LENGTH_LONG).show()
            } catch (t: Throwable) {
                filesDir.deleteRecursively()
                filesDir2.renameTo(filesDir)
                deviceProtectedFilesDir.deleteRecursively()
                deviceProtectedFilesDir2.renameTo(deviceProtectedFilesDir)
                ctx.prefs().edit {
                    clear()
                    oldPrefs.forEach { (key, value) ->
                        when (value) {
                            is String -> putString(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                        }
                    }
                }
                ctx.protectedPrefs().edit {
                    clear()
                    oldProtectedPrefs.forEach { (key, value) ->
                        when (value) {
                            is String -> putString(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                        }
                    }
                }
                onError("r" + t.message)
                Log.w("AdvancedScreen", "error during restore", t)
            } finally {
                wait.countDown()
            }
        }
        wait.await()
        checkVersionUpgrade(ctx)
        transferOldPinnedClips(ctx)
        Settings.getInstance().startListener()
        SubtypeSettings.reloadEnabledSubtypes(ctx)
        val newDictBroadcast = Intent(DictionaryPackConstants.NEW_DICTIONARY_INTENT_ACTION)
        ctx.getActivity()?.sendBroadcast(newDictBroadcast)
        LayoutUtilsCustom.onLayoutFileChanged()
        LayoutUtilsCustom.removeMissingLayouts(ctx)
        (ctx.getActivity() as? SettingsActivity)?.prefChanged()
        SupportedEmojis.load(ctx)
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }
}

@Suppress("UNCHECKED_CAST") // it is checked... but whatever (except string set, because can't check for that))
private fun settingsToJsonStream(settings: Map<String?, Any?>, out: OutputStream) {
    val booleans = settings.filter { it.key is String && it.value is Boolean } as Map<String, Boolean>
    val ints = settings.filter { it.key is String && it.value is Int } as Map<String, Int>
    val longs = settings.filter { it.key is String && it.value is Long } as Map<String, Long>
    val floats = settings.filter { it.key is String && it.value is Float } as Map<String, Float>
    val strings = settings.filter { it.key is String && it.value is String } as Map<String, String>
    val stringSets = settings.filter { it.key is String && it.value is Set<*> } as Map<String, Set<String>>
    // now write
    out.write("boolean settings\n".toByteArray())
    out.write(Json.encodeToString(booleans).toByteArray())
    out.write("\nint settings\n".toByteArray())
    out.write(Json.encodeToString(ints).toByteArray())
    out.write("\nlong settings\n".toByteArray())
    out.write(Json.encodeToString(longs).toByteArray())
    out.write("\nfloat settings\n".toByteArray())
    out.write(Json.encodeToString(floats).toByteArray())
    out.write("\nstring settings\n".toByteArray())
    out.write(Json.encodeToString(strings).toByteArray())
    out.write("\nstring set settings\n".toByteArray())
    out.write(Json.encodeToString(stringSets).toByteArray())
}

private fun readJsonLinesToSettings(list: List<String>, prefs: SharedPreferences): Boolean {
    val i = list.iterator()
    val e = prefs.edit()
    try {
        while (i.hasNext()) {
            when (i.next()) {
                "boolean settings" -> Json.decodeFromString<Map<String, Boolean>>(i.next()).forEach { e.putBoolean(it.key, it.value) }
                "int settings" -> Json.decodeFromString<Map<String, Int>>(i.next()).forEach { e.putInt(it.key, it.value) }
                "long settings" -> Json.decodeFromString<Map<String, Long>>(i.next()).forEach { e.putLong(it.key, it.value) }
                "float settings" -> Json.decodeFromString<Map<String, Float>>(i.next()).forEach { e.putFloat(it.key, it.value) }
                "string settings" -> Json.decodeFromString<Map<String, String>>(i.next()).forEach { e.putString(it.key, it.value) }
                "string set settings" -> Json.decodeFromString<Map<String, Set<String>>>(i.next()).forEach { e.putStringSet(it.key, it.value) }
            }
        }
        e.apply()
        return true
    } catch (e: Exception) {
        return false
    }
}

private fun restoreEntryToDir(zip: ZipInputStream, baseDir: File, entryName: String): Boolean {
    val file = File(baseDir, entryName)
    val canonicalBase = baseDir.canonicalFile
    val canonicalTarget = file.canonicalFile
    if (canonicalTarget.path != canonicalBase.path
        && !canonicalTarget.path.startsWith(canonicalBase.path + File.separator)
    ) return false
    FileUtils.copyStreamToNewFile(zip, file)
    return true
}

private const val PREFS_FILE_NAME = "preferences.json"
private const val PROTECTED_PREFS_FILE_NAME = "protected_preferences.json"

private val backupFilePatterns by lazy { listOf(
    "blacklists${File.separator}.*\\.txt".toRegex(),
    "layouts${File.separator}.*${LayoutUtilsCustom.CUSTOM_LAYOUT_PREFIX}+\\..{0,4}".toRegex(), // can't expect a period at the end, as this would break restoring older backups
    "dicts${File.separator}.*${File.separator}.*user\\.dict".toRegex(),
    "UserHistoryDictionary.*${File.separator}UserHistoryDictionary.*\\.(body|header)".toRegex(),
    "custom_background_image.*".toRegex(),
    "custom_font".toRegex(),
    "custom_emoji_font".toRegex(),
    "clipboard/.*".toRegex(),
) }
