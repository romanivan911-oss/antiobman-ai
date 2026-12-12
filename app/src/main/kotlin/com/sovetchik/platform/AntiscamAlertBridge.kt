package com.sovetchik.platform

import android.content.Context
import com.sovetchik.core.Caregiver
import com.sovetchik.core.SummaryBlock
import com.sovetchik.core.common.AlertMessage
import com.sovetchik.core.common.AlertSeverity

fun AlertNotifier.showHighAlertPush(context: Context, block: SummaryBlock, caregivers: List<Caregiver>): List<String> {
    val msg = AlertMessage(
        sessionId = block.sessionId,
        severity = AlertSeverity.URGENT,
        text = block.text,
        createdAt = block.createdAt
    )
    return showHighAlertPush(context, msg, caregivers)
}

fun NetClient.postSummaryAlert(summaryBlock: SummaryBlock, caregivers: List<Caregiver>): Boolean {
    val msg = AlertMessage(
        sessionId = summaryBlock.sessionId,
        severity = AlertSeverity.URGENT,
        text = summaryBlock.text,
        createdAt = summaryBlock.createdAt
    )
    return postAlert(msg, caregivers)
}
