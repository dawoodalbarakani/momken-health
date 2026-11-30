package com.momken.health.auth

import org.json.JSONArray
import org.json.JSONObject

object DrugImportFileParser {
    fun parse(name: String, content: String): JSONArray {
        require(content.toByteArray(Charsets.UTF_8).size <= 5 * 1024 * 1024) { "File exceeds 5 MB" }
        val products = if (name.endsWith(".json", true)) parseJson(content) else parseCsv(content)
        require(products.length() in 1..10000) { "File must contain 1 to 10000 products" }
        return products
    }

    private fun parseJson(content: String): JSONArray {
        val root = JSONObject(content)
        return root.optJSONArray("products") ?: throw IllegalArgumentException("JSON must contain a products array")
    }

    private fun parseCsv(content: String): JSONArray {
        val rows = csvRows(content)
        require(rows.size >= 2) { "CSV must contain a header and at least one product" }
        val headers = rows.first().map { it.trim().lowercase() }
        val required = listOf("brand_name", "generic_name", "dosage_form", "route", "strength", "strength_normalized", "source_reference", "ingredients")
        val missing = required.filter { it !in headers }
        require(missing.isEmpty()) { "Missing CSV columns: ${missing.joinToString()}" }
        fun field(row: List<String>, key: String): String = headers.indexOf(key).let { if (it >= 0) row.getOrNull(it).orEmpty().trim() else "" }
        val out = JSONArray()
        rows.drop(1).filter { it.any(String::isNotBlank) }.forEachIndexed { index, row ->
            val ingredients = JSONArray()
            field(row, "ingredients").split(';').filter(String::isNotBlank).forEach { token ->
                val parts = token.split(':', limit = 2)
                require(parts.size == 2 && parts.all(String::isNotBlank)) { "CSV row ${index + 2}: ingredients use name:amount;..." }
                ingredients.put(JSONObject().put("name", parts[0].trim()).put("amount", parts[1].trim()))
            }
            val packages = JSONArray()
            field(row, "packages").split(';').filter(String::isNotBlank).forEach { token ->
                val parts = token.split(':', limit = 3)
                require(parts.size >= 1 && parts[0].isNotBlank()) { "CSV row ${index + 2}: invalid packages" }
                packages.put(JSONObject().put("barcode", parts[0].trim()).put("pack_size", parts.getOrNull(1).orEmpty().trim()).put("description", parts.getOrNull(2).orEmpty().trim()))
            }
            out.put(JSONObject()
                .put("brand_name", field(row, "brand_name"))
                .put("generic_name", field(row, "generic_name"))
                .put("dosage_form", field(row, "dosage_form"))
                .put("route", field(row, "route"))
                .put("strength", field(row, "strength"))
                .put("strength_normalized", field(row, "strength_normalized"))
                .put("source_reference", field(row, "source_reference"))
                .put("registration_number", field(row, "registration_number"))
                .put("manufacturer", field(row, "manufacturer"))
                .put("ingredients", ingredients)
                .put("packages", packages))
        }
        return out
    }

    private fun csvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '"' && quoted && i + 1 < input.length && input[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { row.add(cell.toString()); cell.setLength(0) }
                (c == '\n' || c == '\r') && !quoted -> {
                    if (c == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.setLength(0); rows.add(row); row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        require(!quoted) { "CSV contains an unterminated quoted field" }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows
    }
}
