/*
 * Copyright (c) 2026 Argon360 (Tesseract)
 *
 * Multi-step FillResponse clientState tracking and SaveInfo construction
 * adapted from Proton Pass Android (protonpass/android-pass,
 * Copyright (c) 2023-2026 Proton AG), licensed under GPL-3.0-or-later.
 */

package com.passforge.app.autofill

import android.app.assist.AssistStructure
import android.os.Build
import android.os.Bundle
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId

internal object MultiStepSaveState {
    private const val KEY_USERNAME_SESSION = "tf_username_session_id"
    private const val KEY_USERNAME_ID = "tf_username_field_id"
    private const val KEY_PASSWORD_SESSION = "tf_password_session_id"
    private const val KEY_PASSWORD_ID = "tf_password_field_id"
    private const val KEY_DOMAIN = "tf_domain"
    private const val KEY_PACKAGE = "tf_package"

    data class SaveFieldInfo(
        val sessionId: Int,
        val fieldId: AutofillId
    )

    data class ExtractedSaveData(
        val packageName: String?,
        val domain: String?,
        val username: String,
        val password: String
    )

    fun attachSaveInfo(
        responseBuilder: FillResponse.Builder,
        request: FillRequest,
        cluster: FormCluster<AutofillId>,
        packageName: String?,
        webDomain: String?
    ) {
        val pkg = packageName?.lowercase().orEmpty()
        if (pkg in FORBIDDEN_AUTOSAVE_PACKAGES) return

        val isBrowser = isBrowserPackage(pkg)
        val isCompat = (request.flags and FillRequest.FLAG_COMPATIBILITY_MODE_REQUEST) != 0
        val clientState = request.clientState?.let { Bundle(it) } ?: Bundle()
        val sessionId = request.id

        if (!webDomain.isNullOrBlank()) {
            clientState.putString(KEY_DOMAIN, webDomain)
        }
        if (!packageName.isNullOrBlank()) {
            clientState.putString(KEY_PACKAGE, packageName)
        }

        val saveInfoBuilder = when (cluster) {
            is FormCluster.SignUp -> {
                putUsername(clientState, sessionId, cluster.username.id)
                putPassword(clientState, sessionId, cluster.password.id)
                val required = arrayOf(cluster.username.id, cluster.password.id)
                SaveInfo.Builder(
                    SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD,
                    required
                ).apply {
                    if (isCompat) setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
                }
            }

            is FormCluster.Login.UsernameAndPassword -> {
                putUsername(clientState, sessionId, cluster.username.id)
                putPassword(clientState, sessionId, cluster.password.id)
                val required = arrayOf(cluster.username.id, cluster.password.id)
                SaveInfo.Builder(
                    SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD,
                    required
                ).apply {
                    if (isCompat) setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
                }
            }

            is FormCluster.Login.OnlyUsername -> {
                if (isBrowser) return
                putUsername(clientState, sessionId, cluster.username.id)
                val builder = SaveInfo.Builder(
                    SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_EMAIL_ADDRESS,
                    arrayOf(cluster.username.id)
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    builder.setFlags(SaveInfo.FLAG_DELAY_SAVE)
                }
                builder
            }

            is FormCluster.Login.OnlyPassword -> {
                if (isBrowser) return
                val storedUser = getUsername(clientState)
                val required = mutableListOf(cluster.password.id)
                val dataType = if (storedUser != null) {
                    required.add(storedUser.fieldId)
                    SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD
                } else {
                    SaveInfo.SAVE_DATA_TYPE_PASSWORD
                }
                putPassword(clientState, sessionId, cluster.password.id)
                SaveInfo.Builder(dataType, required.toTypedArray()).apply {
                    if (isCompat) setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
                }
            }

            else -> return
        }

        responseBuilder.setClientState(clientState)
        responseBuilder.setSaveInfo(saveInfoBuilder.build())
    }

    fun extractSaveData(request: SaveRequest): ExtractedSaveData? {
        val state = request.clientState
        val userFieldInfo = state?.let(::getUsername)
        val passFieldInfo = state?.let(::getPassword)

        val userNode = findNode(request, userFieldInfo)
        val passNode = findNode(request, passFieldInfo)

        val lastStructure = request.fillContexts.lastOrNull()?.structure
        val fallbackParsed = if (userNode == null && passNode == null && lastStructure != null) {
            AutofillStructureParser.parse(lastStructure)
        } else {
            null
        }

        val rawUser = userNode?.autofillValue?.takeIf { it.isText }?.textValue?.toString()
            ?: fallbackParsed?.usernameValue.orEmpty()
        val rawPass = passNode?.autofillValue?.takeIf { it.isText }?.textValue?.toString()
            ?: fallbackParsed?.passwordValue.orEmpty()

        val username = rawUser.trim()
        val password = AutofillValueFormatters.sanitizeSavedPassword(rawPass)
        if (username.isBlank() && password.isBlank()) return null

        val pkg = state?.getString(KEY_PACKAGE)
            ?: lastStructure?.activityComponent?.packageName
            ?: fallbackParsed?.packageName
        val domain = state?.getString(KEY_DOMAIN)
            ?: fallbackParsed?.webDomain

        return ExtractedSaveData(
            packageName = pkg,
            domain = domain,
            username = username,
            password = password
        )
    }

    private fun putUsername(bundle: Bundle, sessionId: Int, id: AutofillId) {
        bundle.putInt(KEY_USERNAME_SESSION, sessionId)
        bundle.putParcelable(KEY_USERNAME_ID, id)
    }

    private fun putPassword(bundle: Bundle, sessionId: Int, id: AutofillId) {
        bundle.putInt(KEY_PASSWORD_SESSION, sessionId)
        bundle.putParcelable(KEY_PASSWORD_ID, id)
    }

    private fun getUsername(bundle: Bundle): SaveFieldInfo? {
        if (!bundle.containsKey(KEY_USERNAME_SESSION)) return null
        val id = getAutofillId(bundle, KEY_USERNAME_ID) ?: return null
        return SaveFieldInfo(bundle.getInt(KEY_USERNAME_SESSION), id)
    }

    private fun getPassword(bundle: Bundle): SaveFieldInfo? {
        if (!bundle.containsKey(KEY_PASSWORD_SESSION)) return null
        val id = getAutofillId(bundle, KEY_PASSWORD_ID) ?: return null
        return SaveFieldInfo(bundle.getInt(KEY_PASSWORD_SESSION), id)
    }

    private fun getAutofillId(bundle: Bundle, key: String): AutofillId? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bundle.getParcelable(key, AutofillId::class.java)
        } else {
            @Suppress("DEPRECATION")
            bundle.getParcelable(key)
        }

    private fun findNode(request: SaveRequest, fieldInfo: SaveFieldInfo?): AssistStructure.ViewNode? {
        if (fieldInfo == null) return null
        val preferredCtx = request.fillContexts.firstOrNull { it.requestId == fieldInfo.sessionId }
        preferredCtx?.structure?.let { structure ->
            findChildInStructure(structure, fieldInfo.fieldId)?.let { return it }
        }
        // Fallback across all contexts in case a browser or app re-issued session IDs.
        request.fillContexts.forEach { ctx ->
            findChildInStructure(ctx.structure, fieldInfo.fieldId)?.let { return it }
        }
        return null
    }

    private fun findChildInStructure(structure: AssistStructure, id: AutofillId): AssistStructure.ViewNode? {
        for (i in 0 until structure.windowNodeCount) {
            findChildById(structure.getWindowNodeAt(i).rootViewNode, id)?.let { return it }
        }
        return null
    }

    private fun findChildById(node: AssistStructure.ViewNode, id: AutofillId): AssistStructure.ViewNode? {
        if (node.autofillId == id) return node
        for (i in 0 until node.childCount) {
            findChildById(node.getChildAt(i), id)?.let { return it }
        }
        return null
    }
}
