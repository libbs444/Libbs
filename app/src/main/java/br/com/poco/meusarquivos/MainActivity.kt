package br.com.poco.meusarquivos

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.util.Locale

class MainActivity : Activity() {
    private val requestRoot = 41
    private val requestTarget = 42
    private val prefs by lazy { getSharedPreferences("file_manager", MODE_PRIVATE) }
    private var root: DocumentFile? = null
    private var current: DocumentFile? = null
    private val parents = mutableListOf<DocumentFile>()
    private var pendingTransfer: DocumentFile? = null
    private var moveAfterCopy = false
    private var categoryFilter: String? = null
    private lateinit var heading: TextView
    private lateinit var search: EditText
    private lateinit var list: LinearLayout
    private lateinit var empty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFFF5F7FA.toInt()
        window.navigationBarColor = 0xFFF5F7FA.toInt()
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        buildScreen()
        restoreRoot()
        refresh()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF5F6F8.toInt())
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(10))
        }
        heading = TextView(this).apply {
            text = "Meus Arquivos"
            textSize = 28f
            setTextColor(0xFF171B22.toInt())
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        header.addView(heading)
        header.addView(TextView(this).apply {
            text = "Acesse e organize seus arquivos"
            textSize = 14f
            setTextColor(0xFF737B87.toInt())
            setPadding(0, dp(3), 0, dp(12))
        })
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        search = EditText(this).apply {
            hint = "Pesquisar arquivos"
            setSingleLine(true)
            textSize = 15f
            background = null
            setPadding(dp(6), dp(8), dp(6), dp(8))
        }
        searchRow.addView(TextView(this).apply { text = "⌕"; textSize = 25f; setTextColor(0xFF657181.toInt()) })
        searchRow.addView(search, LinearLayout.LayoutParams(0, dp(48), 1f))
        searchRow.addView(TextView(this).apply {
            text = "Buscar"
            textSize = 14f
            setTextColor(0xFF2767C7.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(4), 0)
            setOnClickListener { categoryFilter = null; refresh() }
        })
        header.addView(searchRow)
        page.addView(header)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(22))
        }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        bottom.addView(navItem("⌂", "Início") { categoryFilter = null; current = root; refresh() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        bottom.addView(navItem("▦", "Arquivos") { if (root == null) chooseRoot() else { current = root; categoryFilter = null; refresh() } }, LinearLayout.LayoutParams(0, dp(54), 1f))
        bottom.addView(navItem("☆", "Favoritos") { showFavorites() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        bottom.addView(navItem("⋮", "Mais") { showMoreMenu() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        page.addView(bottom)
        empty = TextView(this).apply { visibility = View.GONE }
        setContentView(page)
        search.setOnEditorActionListener { _, _, _ -> categoryFilter = null; refresh(); true }
    }

    private fun navItem(symbol: String, label: String, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { action() }
            addView(TextView(this@MainActivity).apply { text = symbol; textSize = 23f; setTextColor(0xFF3E526B.toInt()) })
            addView(TextView(this@MainActivity).apply { text = label; textSize = 11f; setTextColor(0xFF596575.toInt()) })
        }

    private fun showMoreMenu() {
        AlertDialog.Builder(this).setTitle("Mais opções")
            .setItems(arrayOf("Escolher pasta", "Nova pasta", "Analisar armazenamento", "Favoritos")) { _, which ->
                when (which) { 0 -> chooseRoot(); 1 -> createFolder(); 2 -> analyze(); 3 -> showFavorites() }
            }.show()
    }

    private fun section(title: String) {
        list.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF202833.toInt())
            setPadding(dp(2), dp(18), 0, dp(10))
        })
    }

    private fun tile(label: String, symbol: String, count: String, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(12), dp(8), dp(12))
            setBackgroundColor(0xFFFFFFFF.toInt())
            isClickable = true
            setOnClickListener { action() }
            addView(TextView(this@MainActivity).apply { text = symbol; textSize = 25f; setPadding(0, 0, 0, dp(5)) })
            addView(TextView(this@MainActivity).apply { text = label; textSize = 14f; setTypeface(null, android.graphics.Typeface.BOLD); setTextColor(0xFF26313D.toInt()) })
            addView(TextView(this@MainActivity).apply { text = count; textSize = 11f; setTextColor(0xFF7A8491.toInt()) })
        }

    private fun categoryFor(file: DocumentFile): String {
        val ext = (file.name ?: "").substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic" -> "Imagens"
            "mp4", "mkv", "3gp", "mov", "webm" -> "Vídeos"
            "mp3", "wav", "m4a", "ogg", "aac", "flac" -> "Áudio"
            "pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx" -> "Documentos"
            "zip", "rar", "7z", "tar", "gz" -> "Compactados"
            else -> "Outros"
        }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 12f
        setOnClickListener { action() }
    }

    private fun chooseRoot() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        startActivityForResult(intent, requestRoot)
    }

    private fun chooseTarget() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        startActivityForResult(intent, requestTarget)
    }

    @Deprecated("Uses the Android document picker for broad API compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val flags = (data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) or
            (data.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try { contentResolver.takePersistableUriPermission(uri, flags) } catch (_: SecurityException) { }
        if (requestCode == requestRoot) {
            prefs.edit().putString("root_uri", uri.toString()).apply()
            root = DocumentFile.fromTreeUri(this, uri)
            current = root
            categoryFilter = null
            parents.clear()
            refresh()
        } else if (requestCode == requestTarget) {
            val target = DocumentFile.fromTreeUri(this, uri)
            val source = pendingTransfer
            if (target != null && source != null) transfer(source, target)
        }
    }

    private fun restoreRoot() {
        val saved = prefs.getString("root_uri", null) ?: return
        try {
            val uri = Uri.parse(saved)
            root = DocumentFile.fromTreeUri(this, uri)
            current = root
        } catch (_: Exception) {
            prefs.edit().remove("root_uri").apply()
        }
    }

    private fun refresh() {
        list.removeAllViews()
        val folder = current
        if (folder == null) {
            heading.text = "Meus Arquivos"
            section("Bem-vindo")
            list.addView(TextView(this).apply {
                text = "Escolha uma pasta para começar a organizar seus arquivos."
                textSize = 15f
                setTextColor(0xFF697586.toInt())
                setPadding(dp(4), dp(4), dp(4), dp(14))
            })
            list.addView(button("Selecionar armazenamento") { chooseRoot() })
            return
        }
        val all = try { folder.listFiles().toList() } catch (_: Exception) { emptyList() }
        if (folder.uri == root?.uri && categoryFilter == null && search.text.isNullOrBlank()) {
            heading.text = "Meus Arquivos"
            val storage = android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path)
            val total = storage.totalBytes
            val free = storage.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(17), dp(16), dp(17), dp(16))
                setBackgroundColor(0xFFE7F0FC.toInt())
            }
            card.addView(TextView(this).apply { text = "Armazenamento interno"; textSize = 16f; setTypeface(null, android.graphics.Typeface.BOLD); setTextColor(0xFF24364C.toInt()) })
            card.addView(TextView(this).apply { text = "${sizeText(used)} usados de ${sizeText(total)}"; textSize = 13f; setTextColor(0xFF52657C.toInt()); setPadding(0, dp(5), 0, dp(10)) })
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = if (total > 0) ((used.toDouble() / total) * 1000).toInt().coerceIn(0, 1000) else 0
            }
            card.addView(bar)
            card.setOnClickListener { analyze() }
            list.addView(card)
            section("Categorias")
            val groups = listOf(
                Triple("Imagens", "▧", "Fotos e imagens"),
                Triple("Vídeos", "▶", "Vídeos"),
                Triple("Áudio", "♫", "Músicas e sons"),
                Triple("Documentos", "▤", "PDFs e documentos"),
                Triple("Compactados", "▱", "ZIP e arquivos compactados"),
                Triple("Outros", "□", "Outros arquivos")
            )
            val counts = all.filter { !it.isDirectory }.groupingBy { categoryFor(it) }.eachCount()
            val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = true }
            groups.forEach { (name, icon, subtitle) ->
                val cell = tile(name, icon, "${counts[name] ?: 0} itens") {
                    categoryFilter = name
                    refresh()
                }
                grid.addView(cell, GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            list.addView(grid)
            section("Pastas")
            val folders = all.filter { it.isDirectory }.sortedBy { it.name?.lowercase(Locale.ROOT) ?: "" }
            if (folders.isEmpty()) list.addView(emptyMessage("Nenhuma pasta encontrada"))
            folders.take(12).forEach { file ->
                list.addView(itemRow("📁  ${file.name ?: "Pasta"}", "Pasta", file) {
                    parents.add(folder); current = file; refresh()
                })
            }
            section("Arquivos recentes")
            val recent = all.filter { !it.isDirectory }.sortedByDescending { it.lastModified() }.take(8)
            if (recent.isEmpty()) list.addView(emptyMessage("Seus arquivos recentes aparecerão aqui"))
            recent.forEach { file ->
                list.addView(itemRow("${fileIcon(file.name ?: "")}  ${file.name ?: "Arquivo"}", sizeText(file.length()), file) { openFile(file) })
            }
            list.addView(button("Abrir todos os arquivos") { categoryFilter = "Todos"; refresh() })
            return
        }
        heading.text = if (categoryFilter != null) categoryFilter!! else (folder.name ?: "Arquivos")
        val back = TextView(this).apply {
            text = "‹  Voltar para início"
            textSize = 14f
            setTextColor(0xFF2767C7.toInt())
            setPadding(dp(3), dp(8), 0, dp(12))
            setOnClickListener { categoryFilter = null; current = root; search.setText(""); refresh() }
        }
        list.addView(back)
        val query = search.text.toString().trim().lowercase(Locale.ROOT)
        val children = all.filter {
            val matchesCategory = categoryFilter == null || categoryFilter == "Todos" ||
                (!it.isDirectory && categoryFor(it) == categoryFilter)
            matchesCategory && (query.isEmpty() || (it.name ?: "").lowercase(Locale.ROOT).contains(query))
        }.sortedWith(compareByDescending<DocumentFile> { it.isDirectory }.thenBy { it.name?.lowercase(Locale.ROOT) ?: "" })
        if (children.isEmpty()) list.addView(emptyMessage(if (query.isEmpty()) "Nenhum arquivo nesta categoria" else "Nenhum resultado encontrado"))
        children.forEach { file ->
            val icon = if (file.isDirectory) "📁" else fileIcon(file.name ?: "")
            val detail = if (file.isDirectory) "Pasta" else sizeText(file.length())
            list.addView(itemRow("$icon  ${file.name ?: "Arquivo"}", detail, file) {
                if (file.isDirectory) { parents.add(current ?: folder); current = file; categoryFilter = null; search.setText(""); refresh() }
                else openFile(file)
            })
        }
    }

    private fun emptyMessage(message: String): View = TextView(this).apply {
        text = message
        textSize = 13f
        setTextColor(0xFF7A8491.toInt())
        setPadding(dp(4), dp(10), dp(4), dp(10))
    }

    private fun itemRow(label: String, detail: String, file: DocumentFile?, action: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(6), dp(10))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        val textBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setOnClickListener { action() }
        }
        textBox.addView(TextView(this).apply {
            text = label
            textSize = 15f
            maxLines = 1
            setTextColor(0xFF202A35.toInt())
        })
        textBox.addView(TextView(this).apply {
            text = detail
            textSize = 12f
            setTextColor(0xFF758191.toInt())
            setPadding(0, dp(3), 0, 0)
        })
        row.addView(textBox, LinearLayout.LayoutParams(0, -2, 1f))
        if (file != null) {
            row.addView(TextView(this).apply {
                text = "⋮"
                textSize = 24f
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, dp(12), 0)
                setOnClickListener { showActions(file) }
            })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(row)
            addView(View(this@MainActivity).apply { setBackgroundColor(0xFFE9EDF2.toInt()) }, LinearLayout.LayoutParams(-1, dp(1)))
        }
    }

    private fun showActions(file: DocumentFile) {
        val actions = arrayOf("Abrir", "Adicionar aos favoritos", "Copiar para…", "Mover para…", "Renomear", "Excluir", "Compartilhar", "Informações")
        AlertDialog.Builder(this).setTitle(file.name ?: "Arquivo").setItems(actions) { _, which ->
            when (which) {
                0 -> if (file.isDirectory) {
                    parents.add(current ?: root ?: file)
                    current = file
                    refresh()
                } else openFile(file)
                1 -> addFavorite(file)
                2, 3 -> { pendingTransfer = file; moveAfterCopy = which == 3; chooseTarget() }
                4 -> rename(file)
                5 -> AlertDialog.Builder(this).setMessage("Excluir ${file.name}?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Excluir") { _, _ ->
                        toast(if (file.delete()) "Item excluído" else "Não foi possível excluir")
                        refresh()
                    }.show()
                6 -> share(file)
                7 -> AlertDialog.Builder(this).setTitle("Informações")
                    .setMessage("Nome: ${file.name}\nTipo: ${if (file.isDirectory) "Pasta" else contentResolver.getType(file.uri) ?: "Desconhecido"}\nTamanho: ${if (file.isDirectory) "—" else sizeText(file.length())}")
                    .setPositiveButton("OK", null).show()
            }
        }.show()
    }

    private fun addFavorite(file: DocumentFile) {
        if (file.isDirectory) {
            toast("Nesta versão, favoritos guardam arquivos; pastas podem ser abertas pela navegação.")
            return
        }
        val saved = prefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        saved.add(file.uri.toString())
        prefs.edit().putStringSet("favorites", saved).apply()
        toast("Adicionado aos favoritos")
    }

    private fun showFavorites() {
        val saved = prefs.getStringSet("favorites", emptySet())?.toList().orEmpty()
        val docs = saved.mapNotNull { try { DocumentFile.fromSingleUri(this, Uri.parse(it)) } catch (_: Exception) { null } }
        if (docs.isEmpty()) { toast("Nenhum favorito disponível"); return }
        AlertDialog.Builder(this).setTitle("Favoritos")
            .setItems(docs.map { it.name ?: "Arquivo" }.toTypedArray()) { _, index -> openFile(docs[index]) }
            .setNeutralButton("Limpar") { _, _ -> prefs.edit().remove("favorites").apply() }
            .setNegativeButton("Fechar", null).show()
    }

    private fun createFolder() {
        val folder = current ?: run { chooseRoot(); return }
        val input = EditText(this).apply { hint = "Nome da pasta" }
        AlertDialog.Builder(this).setTitle("Nova pasta").setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Criar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty() && folder.createDirectory(name) == null) toast("Não foi possível criar a pasta")
                refresh()
            }.show()
    }

    private fun rename(file: DocumentFile) {
        val input = EditText(this).apply { setText(file.name ?: ""); selectAll() }
        AlertDialog.Builder(this).setTitle("Renomear").setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty() || !file.renameTo(name)) toast("Não foi possível renomear")
                refresh()
            }.show()
    }

    private fun transfer(source: DocumentFile, destination: DocumentFile) {
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        val dialog = AlertDialog.Builder(this).setTitle(if (moveAfterCopy) "Movendo" else "Copiando")
            .setMessage("Transferindo arquivos. Aguarde.")
            .setView(progress).setCancelable(false).create()
        dialog.show()
        Thread {
            val message = try {
                copyInto(source, destination)
                if (moveAfterCopy && !source.delete()) "Copiado, mas o Android não permitiu excluir o original"
                else if (moveAfterCopy) "Item movido" else "Item copiado"
            } catch (e: Exception) {
                "Falha: ${e.message ?: "verifique as permissões"}"
            }
            runOnUiThread {
                if (!isFinishing) dialog.dismiss()
                toast(message)
                pendingTransfer = null
                refresh()
            }
        }.start()
    }

    private fun copyInto(source: DocumentFile, destination: DocumentFile) {
        var ancestor: DocumentFile? = destination
        while (ancestor != null) {
            if (ancestor.uri == source.uri) throw IOException("O destino não pode ficar dentro da origem")
            ancestor = ancestor.parentFile
        }
        val name = source.name ?: "Arquivo"
        if (source.isDirectory) {
            val target = destination.createDirectory(uniqueName(destination, name, true))
                ?: throw IOException("Não foi possível criar a pasta de destino")
            source.listFiles().forEach { copyInto(it, target) }
        } else {
            val mime = contentResolver.getType(source.uri) ?: "application/octet-stream"
            val target = destination.createFile(mime, uniqueName(destination, name, false))
                ?: throw IOException("Não foi possível criar o arquivo de destino")
            val input = contentResolver.openInputStream(source.uri) ?: throw IOException("Não foi possível ler o arquivo")
            val output = contentResolver.openOutputStream(target.uri, "w") ?: throw IOException("Não foi possível gravar o arquivo")
            input.use { src -> output.use { dst -> src.copyTo(dst) } }
        }
    }

    private fun uniqueName(folder: DocumentFile, original: String, directory: Boolean): String {
        if (folder.findFile(original) == null) return original
        val dot = if (directory) -1 else original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val extension = if (dot > 0) original.substring(dot) else ""
        var index = 1
        while (folder.findFile("$base ($index)$extension") != null) index++
        return "$base ($index)$extension"
    }

    private fun analyze() {
        val folder = root ?: run { toast("Escolha uma pasta primeiro"); return }
        val dialog = AlertDialog.Builder(this).setTitle("Analisando")
            .setMessage("Contando arquivos e pastas…").setNegativeButton("Fechar", null).create()
        dialog.show()
        Thread {
            var files = 0L
            var folders = 0L
            var bytes = 0L
            val stack = java.util.ArrayDeque<DocumentFile>()
            stack.add(folder)
            while (stack.isNotEmpty()) {
                val entry = stack.removeLast()
                if (entry.isDirectory) {
                    folders++
                    try { entry.listFiles().forEach { stack.add(it) } } catch (_: Exception) { }
                } else {
                    files++
                    bytes += try { entry.length().coerceAtLeast(0L) } catch (_: Exception) { 0L }
                }
            }
            runOnUiThread {
                if (!isFinishing) {
                    dialog.setTitle("Análise concluída")
                    dialog.setMessage("Pastas: $folders\nArquivos: $files\nTamanho total: ${sizeText(bytes)}")
                    dialog.setButton(AlertDialog.BUTTON_POSITIVE, "OK") { _, _ -> dialog.dismiss() }
                }
            }
        }.start()
    }

    private fun openFile(file: DocumentFile) {
        try {
            val mime = contentResolver.getType(file.uri) ?: "*/*"
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) { toast("Não há aplicativo disponível para abrir este arquivo") }
    }

    private fun share(file: DocumentFile) {
        try {
            val send = Intent(Intent.ACTION_SEND).setType(contentResolver.getType(file.uri) ?: "*/*")
                .putExtra(Intent.EXTRA_STREAM, file.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, "Compartilhar arquivo"))
        } catch (_: Exception) { toast("Não foi possível compartilhar") }
    }

    private fun fileIcon(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic" -> "🖼️"
        "mp4", "mkv", "3gp", "mov", "webm" -> "🎬"
        "mp3", "wav", "m4a", "ogg", "aac" -> "🎵"
        "pdf" -> "📕"
        "zip", "rar", "7z", "tar", "gz" -> "🗜️"
        else -> "📄"
    }

    private fun sizeText(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
        else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
