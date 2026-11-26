package com.example.manajerku.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanStep
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PlanHierarchyExporter {

    private data class TreeNode(
        val id: String,
        val title: String,
        val isCompleted: Boolean,
        val estimatedCost: Double,
        val currentSaved: Double,
        val targetDate: Long?,
        val isRoot: Boolean = false,
        val children: MutableList<TreeNode> = mutableListOf(),
        var depth: Int = 0,
        var x: Float = 0f,
        var y: Float = 0f,
        var width: Float = 240f,
        var height: Float = 90f,
        var subtreeWidth: Float = 0f
    )

    private fun sanitizeFilename(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(30)
    }

    private fun escapeXml(str: String): String {
        return str
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun buildTree(plan: PlanItem): TreeNode {
        val root = TreeNode(
            id = "root",
            title = plan.title,
            isCompleted = plan.completedStepsCount == plan.totalStepsCount && plan.totalStepsCount > 0,
            estimatedCost = plan.estimatedCost,
            currentSaved = plan.currentSaved,
            targetDate = plan.targetDate,
            isRoot = true
        )

        fun addStepNodes(parent: TreeNode, steps: List<PlanStep>) {
            for (step in steps) {
                val node = TreeNode(
                    id = step.id,
                    title = step.title,
                    isCompleted = step.isCompleted,
                    estimatedCost = step.estimatedCost,
                    currentSaved = step.currentSaved,
                    targetDate = step.targetDate
                )
                parent.children.add(node)
                if (step.substeps.isNotEmpty()) {
                    addStepNodes(node, step.substeps)
                }
            }
        }

        addStepNodes(root, plan.steps)
        return root
    }

    private fun computeSubtreeWidth(node: TreeNode, nodeWidth: Float, horizontalGap: Float): Float {
        if (node.children.isEmpty()) {
            node.subtreeWidth = nodeWidth + horizontalGap
            return node.subtreeWidth
        }
        var total = 0f
        for (child in node.children) {
            total += computeSubtreeWidth(child, nodeWidth, horizontalGap)
        }
        node.subtreeWidth = total.coerceAtLeast(nodeWidth + horizontalGap)
        return node.subtreeWidth
    }

    private fun assignCoordinates(
        node: TreeNode,
        startX: Float,
        depth: Int,
        nodeWidth: Float,
        nodeHeight: Float,
        horizontalGap: Float,
        verticalGap: Float,
        startY: Float
    ) {
        node.depth = depth
        node.y = startY + depth * (nodeHeight + verticalGap)
        node.width = nodeWidth
        node.height = nodeHeight

        if (node.children.isEmpty()) {
            node.x = startX + (node.subtreeWidth - nodeWidth - horizontalGap) / 2f
        } else {
            var currentX = startX
            for (child in node.children) {
                assignCoordinates(
                    child,
                    currentX,
                    depth + 1,
                    nodeWidth,
                    nodeHeight,
                    horizontalGap,
                    verticalGap,
                    startY
                )
                currentX += child.subtreeWidth
            }
            val firstChild = node.children.first()
            val lastChild = node.children.last()
            node.x = ((firstChild.x + lastChild.x) / 2f)
        }
    }

    private fun collectAllNodes(node: TreeNode, list: MutableList<TreeNode>) {
        list.add(node)
        for (child in node.children) {
            collectAllNodes(child, list)
        }
    }

    // ==========================================
    // 1. GENERATOR: TREE DIAGRAM BITMAP (PNG)
    // ==========================================

    fun generateTreeDiagramBitmap(plan: PlanItem): Bitmap {
        val root = buildTree(plan)

        val nodeWidth = 260f
        val nodeHeight = 100f
        val horizontalGap = 50f
        val verticalGap = 90f
        val padding = 80f
        val headerHeight = 160f

        computeSubtreeWidth(root, nodeWidth, horizontalGap)
        assignCoordinates(root, padding, 0, nodeWidth, nodeHeight, horizontalGap, verticalGap, padding + headerHeight)

        val allNodes = mutableListOf<TreeNode>()
        collectAllNodes(root, allNodes)

        val minX = allNodes.minOf { it.x }
        val maxX = allNodes.maxOf { it.x + it.width }
        val maxY = allNodes.maxOf { it.y + it.height }

        val contentWidth = maxX - minX
        val canvasWidth = (contentWidth + (padding * 2)).coerceAtLeast(1080f).toInt()
        val canvasHeight = (maxY + padding + 40f).coerceAtLeast(700f).toInt()

        val offsetX = (canvasWidth - contentWidth) / 2f - minX
        for (n in allNodes) {
            n.x += offsetX
        }

        val bitmap = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.rgb(255, 255, 255))

        // Draw.io style faint grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            strokeWidth = 1f
        }
        val gridSize = 24f
        var gx = 0f
        while (gx < canvasWidth) {
            canvas.drawLine(gx, 0f, gx, canvasHeight.toFloat(), gridPaint)
            gx += gridSize
        }
        var gy = 0f
        while (gy < canvasHeight) {
            canvas.drawLine(0f, gy, canvasWidth.toFloat(), gy, gridPaint)
            gy += gridSize
        }

        // Header
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mainTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subStatsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 185, 129)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("MANAJERKU • BAGAN HIERARKI PERENCANAAN", padding, padding, brandPaint)
        canvas.drawText(plan.title, padding, padding + 42f, mainTitlePaint)
        val statsText = "Progres: ${plan.progressPercentage}%  •  Terkumpul: ${CurrencyFormatter.formatRupiah(plan.currentSaved)} / Target: ${CurrencyFormatter.formatRupiah(plan.estimatedCost)}"
        canvas.drawText(statsText, padding, padding + 74f, subStatsPaint)

        // Connecting Lines
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            style = Paint.Style.FILL
        }

        fun drawLines(parent: TreeNode) {
            val parentBottomX = parent.x + (parent.width / 2f)
            val parentBottomY = parent.y + parent.height

            for (child in parent.children) {
                val childTopX = child.x + (child.width / 2f)
                val childTopY = child.y

                canvas.drawLine(parentBottomX, parentBottomY, childTopX, childTopY, linePaint)
                canvas.drawCircle(parentBottomX, parentBottomY, 3.5f, dotPaint)
                canvas.drawCircle(childTopX, childTopY, 3.5f, dotPaint)

                drawLines(child)
            }
        }
        drawLines(root)

        // Node Boxes
        val nodeBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val nodeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val nodeTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val nodeMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val nodeMoneyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(5, 150, 105)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        for (n in allNodes) {
            val rect = RectF(n.x, n.y, n.x + n.width, n.y + n.height)

            if (n.isRoot) {
                nodeBoxPaint.color = Color.rgb(239, 246, 255)
                nodeStrokePaint.color = Color.rgb(59, 130, 246)
                nodeStrokePaint.strokeWidth = 2.5f
            } else if (n.isCompleted) {
                nodeBoxPaint.color = Color.rgb(240, 253, 244)
                nodeStrokePaint.color = Color.rgb(16, 185, 129)
                nodeStrokePaint.strokeWidth = 2f
            } else {
                nodeBoxPaint.color = Color.rgb(255, 255, 255)
                nodeStrokePaint.color = Color.rgb(148, 163, 184)
                nodeStrokePaint.strokeWidth = 1.5f
            }

            canvas.drawRoundRect(rect, 14f, 14f, nodeBoxPaint)
            canvas.drawRoundRect(rect, 14f, 14f, nodeStrokePaint)

            var textY = n.y + 34f
            val textX = n.x + 16f

            val statusPrefix = if (n.isRoot) "🎯 " else if (n.isCompleted) "✓ " else "○ "
            val maxChars = 20
            val displayTitle = if (n.title.length > maxChars) n.title.take(maxChars - 3) + "..." else n.title
            canvas.drawText("$statusPrefix$displayTitle", textX, textY, nodeTitlePaint)

            textY += 24f
            if (n.estimatedCost > 0 || n.currentSaved > 0) {
                val moneyText = if (n.estimatedCost > 0) {
                    "Rp ${CurrencyFormatter.formatShortRupiah(n.currentSaved)} / ${CurrencyFormatter.formatShortRupiah(n.estimatedCost)}"
                } else {
                    CurrencyFormatter.formatRupiah(n.currentSaved)
                }
                canvas.drawText(moneyText, textX, textY, nodeMoneyPaint)
            } else if (n.targetDate != null) {
                canvas.drawText("Target: ${DateFormatter.formatShortDate(n.targetDate)}", textX, textY, nodeMetaPaint)
            } else {
                canvas.drawText(if (n.isCompleted) "Selesai" else "Belum Selesai", textX, textY, nodeMetaPaint)
            }

            if (n.targetDate != null && (n.estimatedCost > 0 || n.currentSaved > 0)) {
                textY += 20f
                canvas.drawText("Tenggat: ${DateFormatter.formatShortDate(n.targetDate)}", textX, textY, nodeMetaPaint)
            }
        }

        return bitmap
    }

    // ==========================================
    // 2. GENERATOR: DRAW.IO XML (.drawio)
    // ==========================================

    fun generateDrawioXml(plan: PlanItem): String {
        val root = buildTree(plan)

        val nodeWidth = 220f
        val nodeHeight = 80f
        val horizontalGap = 40f
        val verticalGap = 80f
        val startY = 60f

        computeSubtreeWidth(root, nodeWidth, horizontalGap)
        assignCoordinates(root, 60f, 0, nodeWidth, nodeHeight, horizontalGap, verticalGap, startY)

        val allNodes = mutableListOf<TreeNode>()
        collectAllNodes(root, allNodes)

        val sb = StringBuilder()
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).format(Date())

        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<mxfile host=\"app.diagrams.net\" modified=\"$now\" agent=\"Manajerku App\" version=\"21.0.0\" type=\"device\">\n")
        sb.append("  <diagram id=\"hierarki_${sanitizeFilename(plan.title)}\" name=\"Hierarki ${escapeXml(plan.title)}\">\n")
        sb.append("    <mxGraphModel dx=\"1400\" dy=\"1000\" grid=\"1\" gridSize=\"10\" guides=\"1\" tooltips=\"1\" connect=\"1\" arrows=\"1\" fold=\"1\" page=\"1\" pageScale=\"1\" pageWidth=\"2000\" pageHeight=\"1400\" math=\"0\" shadow=\"0\">\n")
        sb.append("      <root>\n")
        sb.append("        <mxCell id=\"0\"/>\n")
        sb.append("        <mxCell id=\"1\" parent=\"0\"/>\n")

        for (n in allNodes) {
            val cellId = "node_${n.id}"
            val titleEsc = escapeXml(n.title)

            val statusIcon = if (n.isRoot) "🎯 " else if (n.isCompleted) "[✓] " else "[  ] "
            var label = "$statusIcon$titleEsc"

            if (n.estimatedCost > 0 || n.currentSaved > 0) {
                label += "&#xa;Terkumpul: ${CurrencyFormatter.formatRupiah(n.currentSaved)}"
                if (n.estimatedCost > 0) {
                    label += " / ${CurrencyFormatter.formatRupiah(n.estimatedCost)}"
                }
            }
            if (n.targetDate != null) {
                label += "&#xa;Tenggat: ${DateFormatter.formatShortDate(n.targetDate)}"
            }

            val fillColor = if (n.isRoot) "#E0F2FE" else if (n.isCompleted) "#DCFCE7" else "#FFFFFF"
            val strokeColor = if (n.isRoot) "#0284C7" else if (n.isCompleted) "#16A34A" else "#94A3B8"
            val strokeWidth = if (n.isRoot) "2.5" else "1.5"

            val style = "rounded=1;whiteSpace=wrap;html=1;fillColor=$fillColor;strokeColor=$strokeColor;strokeWidth=$strokeWidth;fontColor=#0F172A;fontSize=12;fontStyle=${if (n.isRoot) "1" else "0"};arcSize=14;"

            sb.append("        <mxCell id=\"$cellId\" value=\"$label\" style=\"$style\" vertex=\"1\" parent=\"1\">\n")
            sb.append("          <mxGeometry x=\"${n.x.toInt()}\" y=\"${n.y.toInt()}\" width=\"${n.width.toInt()}\" height=\"${n.height.toInt()}\" as=\"geometry\"/>\n")
            sb.append("        </mxCell>\n")
        }

        fun writeEdges(parent: TreeNode) {
            val parentCellId = "node_${parent.id}"
            for (child in parent.children) {
                val childCellId = "node_${child.id}"
                val edgeId = "edge_${parent.id}_${child.id}"
                val edgeStyle = "edgeStyle=straight;rounded=0;orthogonalLoop=1;jettySize=auto;html=1;strokeColor=#475569;strokeWidth=2;endArrow=none;"

                sb.append("        <mxCell id=\"$edgeId\" edge=\"1\" parent=\"1\" source=\"$parentCellId\" target=\"$childCellId\" style=\"$edgeStyle\">\n")
                sb.append("          <mxGeometry relative=\"1\" as=\"geometry\"/>\n")
                sb.append("        </mxCell>\n")

                writeEdges(child)
            }
        }
        writeEdges(root)

        sb.append("      </root>\n")
        sb.append("    </mxGraphModel>\n")
        sb.append("  </diagram>\n")
        sb.append("</mxfile>\n")

        return sb.toString()
    }

    // ==========================================
    // 3. GENERATOR: PDF DOCUMENT (.pdf)
    // ==========================================

    fun generatePdfDocument(plan: PlanItem): PdfDocument {
        val root = buildTree(plan)
        val allNodes = mutableListOf<TreeNode>()
        fun flatten(n: TreeNode, depth: Int = 0) {
            n.depth = depth
            allNodes.add(n)
            for (c in n.children) {
                flatten(c, depth + 1)
            }
        }
        for (stepNode in root.children) {
            flatten(stepNode, 0)
        }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f

        val pdfDoc = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 10f
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
        }
        val boldTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val greenTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 185, 129)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val grayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 10f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        val branchLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            strokeWidth = 1.2f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDoc.startPage(pageInfo)
        var canvas = page.canvas

        var y = margin

        canvas.drawText("MANAJERKU • HIERARKI PERENCANAAN", margin, y, headerSubtitlePaint)
        y += 24f
        canvas.drawText(plan.title, margin, y, titlePaint)
        y += 18f

        val boxHeight = 65f
        val boxRect = RectF(margin, y, pageWidth - margin, y + boxHeight)
        canvas.drawRoundRect(boxRect, 10f, 10f, cardPaint)

        val boxY = y + 20f
        canvas.drawText("Progress: ${plan.progressPercentage}%  (${plan.completedStepsCount}/${plan.totalStepsCount} Tahap Selesai)", margin + 14f, boxY, boldTextPaint)
        canvas.drawText(
            "Terkumpul: ${CurrencyFormatter.formatRupiah(plan.currentSaved)}  /  Target: ${CurrencyFormatter.formatRupiah(plan.estimatedCost)}",
            margin + 14f,
            boxY + 18f,
            greenTextPaint
        )
        if (plan.targetDate != null) {
            canvas.drawText(
                "Target Selesai: ${DateFormatter.formatShortDate(plan.targetDate)}",
                margin + 14f,
                boxY + 34f,
                grayTextPaint
            )
        }

        y += boxHeight + 20f
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 20f

        canvas.drawText("DAFTAR TAHAPAN & SUB-LANGKAH", margin, y, headerSubtitlePaint)
        y += 18f

        if (allNodes.isEmpty()) {
            canvas.drawText("Belum ada tahapan pada rencana ini.", margin, y + 10f, grayTextPaint)
        } else {
            for (item in allNodes) {
                if (y > pageHeight - margin - 35f) {
                    pdfDoc.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDoc.startPage(pageInfo)
                    canvas = page.canvas
                    y = margin + 15f
                }

                val indent = margin + (item.depth * 20f)
                val checkText = if (item.isCompleted) "[✓] " else "[  ] "
                val checkColor = if (item.isCompleted) greenTextPaint else grayTextPaint

                if (item.depth > 0) {
                    canvas.drawText("├── ", indent - 16f, y, branchLinePaint)
                }

                canvas.drawText(checkText, indent, y, checkColor)
                val textX = indent + 22f

                val stepTitlePaint = if (item.depth == 0) boldTextPaint else textPaint
                canvas.drawText(item.title, textX, y, stepTitlePaint)

                val subDetails = mutableListOf<String>()
                if (item.estimatedCost > 0 || item.currentSaved > 0) {
                    subDetails.add("Terkumpul: ${CurrencyFormatter.formatRupiah(item.currentSaved)} / Target: ${CurrencyFormatter.formatRupiah(item.estimatedCost)}")
                }
                if (item.targetDate != null) {
                    subDetails.add("Deadline: ${DateFormatter.formatShortDate(item.targetDate)}")
                }

                if (subDetails.isNotEmpty()) {
                    y += 14f
                    canvas.drawText(subDetails.joinToString(" • "), textX, y, grayTextPaint)
                }

                y += 20f
            }
        }

        pdfDoc.finishPage(page)
        return pdfDoc
    }

    // ==========================================
    // 4. SAVE TO INTERNAL DOWNLOADS (Scoped Storage)
    // ==========================================

    /**
     * Menyimpan file langsung ke penyimpanan internal (folder Download/Manajerku).
     * Bekerja di semua versi Android (Android 10+ menggunakan MediaStore tanpa butuh permission,
     * Android 9- menggunakan public download folder).
     */
    fun saveToInternalDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        writeBytes: (OutputStream) -> Unit
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Manajerku")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw Exception("Gagal membuat file di folder Download")

            resolver.openOutputStream(uri)?.use { os ->
                writeBytes(os)
            }

            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)

            return "Download/Manajerku/$fileName"
        } else {
            val downloadFolder = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Manajerku"
            )
            if (!downloadFolder.exists()) {
                downloadFolder.mkdirs()
            }
            val targetFile = File(downloadFolder, fileName)
            FileOutputStream(targetFile).use { os ->
                writeBytes(os)
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf(mimeType), null)
            return "Download/Manajerku/$fileName"
        }
    }

    // ==========================================
    // 5. PUBLIC ACTIONS (DOWNLOAD & SHARE)
    // ==========================================

    fun downloadTreeDiagramImage(context: Context, plan: PlanItem): String {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.png"
        val bitmap = generateTreeDiagramBitmap(plan)
        return saveToInternalDownloads(context, fileName, "image/png") { os ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os)
            os.flush()
        }
    }

    fun downloadDrawioFile(context: Context, plan: PlanItem): String {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.drawio"
        val xml = generateDrawioXml(plan)
        return saveToInternalDownloads(context, fileName, "application/xml") { os ->
            os.write(xml.toByteArray(Charsets.UTF_8))
            os.flush()
        }
    }

    fun downloadPdf(context: Context, plan: PlanItem): String {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.pdf"
        val pdfDoc = generatePdfDocument(plan)
        return saveToInternalDownloads(context, fileName, "application/pdf") { os ->
            pdfDoc.writeTo(os)
            os.flush()
            pdfDoc.close()
        }
    }

    fun exportToTreeDiagramImage(context: Context, plan: PlanItem): Uri {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.png"
        val file = File(context.cacheDir, fileName)
        val bitmap = generateTreeDiagramBitmap(plan)
        FileOutputStream(file).use { os ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os)
            os.flush()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportToDrawioFile(context: Context, plan: PlanItem): Uri {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.drawio"
        val file = File(context.cacheDir, fileName)
        file.writeText(generateDrawioXml(plan), Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportToPdf(context: Context, plan: PlanItem): Uri {
        val fileName = "Hierarki_${sanitizeFilename(plan.title)}_${System.currentTimeMillis()}.pdf"
        val file = File(context.cacheDir, fileName)
        val pdfDoc = generatePdfDocument(plan)
        FileOutputStream(file).use { os ->
            pdfDoc.writeTo(os)
            os.flush()
            pdfDoc.close()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Bagikan $title")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
