package com.example

import com.example.domain.ConditionOperator
import com.example.domain.WorkflowCodec
import com.example.domain.WorkflowDefinition
import com.example.domain.WorkflowEdge
import com.example.domain.WorkflowExecutionCallbacks
import com.example.domain.WorkflowGraph
import com.example.domain.WorkflowNode
import com.example.domain.WorkflowNodeConfig
import com.example.domain.WorkflowNodeRunStatus
import com.example.domain.WorkflowNodeType
import com.example.domain.WorkflowRunState
import com.example.domain.WorkflowRunner
import com.example.domain.WorkflowTemplates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkflowEngineTest {

    @Test
    fun `topological sort validates templates cleanly`() {
        WorkflowTemplates.all().forEach { tpl ->
            val res = WorkflowGraph.validate(tpl)
            assertTrue("Template ${tpl.name} should be valid: ${res.errors}", res.isValid)
            assertEquals(tpl.nodes.size, res.orderedNodeIds.size)
        }
    }

    @Test
    fun `cycle detection rejects looping wires`() {
        val a = WorkflowNode(id = "a", type = WorkflowNodeType.TRIGGER, title = "A", x = 0f, y = 0f)
        val b = WorkflowNode(id = "b", type = WorkflowNodeType.AI_AGENT, title = "B", x = 100f, y = 0f)
        val wf = WorkflowDefinition(
            id = "wf_cycle",
            name = "Loop Test",
            nodes = listOf(a, b),
            edges = listOf(WorkflowEdge("e1", "a", "out", "b", "in"))
        )
        assertTrue(WorkflowGraph.wouldCreateCycle(wf, "b", "a"))
        assertFalse(WorkflowGraph.wouldCreateCycle(wf, "a", "b"))
    }

    @Test
    fun `template interpolation resolves input, last, and node output`() {
        val out = WorkflowGraph.interpolate(
            template = "Topic={{input}} | Last={{last.output}} | Search={{tool_search.output}}",
            inputText = "Compose",
            lastOutput = "Draft",
            outputsByNodeId = mapOf("tool_search" to "3 hits")
        )
        assertEquals("Topic=Compose | Last=Draft | Search=3 hits", out)
    }

    @Test
    fun `export redacts inline secrets and import flags missing connectors`() {
        val mcpNode = WorkflowNode(
            id = "mcp_1",
            type = WorkflowNodeType.MCP_CONNECTOR,
            title = "Docs MCP",
            config = WorkflowNodeConfig(
                connectorId = 99L,
                connectorNameHint = "DocsServer",
                promptTemplate = "Check api_key=sk_live_secret123 for {{input}}"
            )
        )
        val wf = WorkflowDefinition(id = "wf_sec", name = "Secret Test", nodes = listOf(mcpNode))
        val exported = WorkflowCodec.exportSingleJson(wf)
        assertFalse(exported.contains("sk_live_secret123"))
        assertTrue(exported.contains("[REDACTED]"))

        val imported = WorkflowCodec.importSingleJson(
            rawJson = exported,
            existingWorkflowIds = setOf("wf_sec"),
            knownConnectorIds = emptyMap()
        )
        assertTrue(imported.workflow != null)
        assertTrue(imported.workflow!!.id != "wf_sec")
        assertTrue(imported.missingConnectorHints.contains("DocsServer"))
    }

    @Test
    fun `runner skips false branch when condition evaluates true`() = runBlocking {
        val tpl = WorkflowTemplates.keywordTriageTemplate()
        var lastState = WorkflowRunState()
        val callbacks = object : WorkflowExecutionCallbacks {
            override suspend fun runAiAgent(node: WorkflowNode, resolvedPrompt: String) =
                Result.success("AI:$resolvedPrompt")
            override suspend fun runWebSearch(query: String) = Result.success("SEARCH:$query")
            override suspend fun readWebpage(url: String) = Result.success("PAGE:$url")
            override suspend fun saveToMemory(title: String, category: String, content: String) =
                Result.success("SAVED:$title")
            override suspend fun invokeMcpConnector(node: WorkflowNode, queryInput: String) =
                Result.success("MCP:$queryInput")
            override fun playSfxAlert(message: String) = "SFX:$message"
            override fun speakTts(text: String) = "TTS:$text"
            override fun postToChat(label: String, text: String) = Unit
            override fun onStateUpdate(state: WorkflowRunState) { lastState = state }
        }

        val finished = WorkflowRunner.execute(
            workflow = tpl,
            inputOverride = "URGENT deploy check",
            availableConnectors = emptyList(),
            callbacks = callbacks
        )
        assertEquals(WorkflowNodeRunStatus.SUCCESS, finished.nodeResults["tool_alert"]?.status)
        assertEquals(WorkflowNodeRunStatus.SKIPPED, finished.nodeResults["agent_calm"]?.status)
        assertEquals(WorkflowNodeRunStatus.SUCCESS, finished.nodeResults["out_triage"]?.status)
        assertTrue(lastState.finalOutput.startsWith("SFX:"))
    }

    @Test
    fun `condition evaluator supports all operators safely`() {
        assertTrue(WorkflowGraph.evaluateCondition(ConditionOperator.CONTAINS, "urgent", "Very Urgent Alert"))
        assertTrue(WorkflowGraph.evaluateCondition(ConditionOperator.EQUALS, "ok", " OK "))
        assertTrue(WorkflowGraph.evaluateCondition(ConditionOperator.NOT_EMPTY, "", "data"))
        assertTrue(WorkflowGraph.evaluateCondition(ConditionOperator.REGEX, "v\\d+\\.\\d+", "Release v1.2"))
        assertFalse(WorkflowGraph.evaluateCondition(ConditionOperator.REGEX, "[invalid", "Release v1.2"))
    }
}
