import { ControlRoomGraphStore } from "../storage/indexedDbStores";

export interface SimulatedUiNode {
  className: string;
  text: string;
  isClickable: boolean;
  bounds: string;
}

export interface SimulatorDeviceState {
  activeScreenTitle: string;
  activePackage: string;
  wifiEnabled: boolean;
  bluetoothEnabled: boolean;
  lastGestureNote: string;
  nodes: SimulatedUiNode[];
}

export interface PlannedAction {
  type:
    | "OPEN_SETTINGS"
    | "OPEN_APP"
    | "CLICK_TEXT"
    | "PRESS_BACK"
    | "PRESS_HOME"
    | "GRAPH_REMEMBER"
    | "READ_SCREEN";
  target: string;
  value: string;
  rationale: string;
}

export interface ControlRoomExecutionReport {
  taskId: number;
  prompt: string;
  engineUsed: string;
  status: "SIMULATED" | "FAILED";
  stepLogs: string[];
  summary: string;
}

export class WebControlRoomSimulator {
  private state: SimulatorDeviceState = this.buildHomeState("Simulator standing by on Home");

  getState(): SimulatorDeviceState {
    return this.state;
  }

  private buildHomeState(note: string): SimulatorDeviceState {
    return {
      activeScreenTitle: "Android Home",
      activePackage: "com.android.launcher3",
      wifiEnabled: this.state?.wifiEnabled ?? true,
      bluetoothEnabled: this.state?.bluetoothEnabled ?? false,
      lastGestureNote: note,
      nodes: [
        { className: "TextView", text: "Settings", isClickable: true, bounds: "[64,280][260,380]" },
        { className: "TextView", text: "Icynigma.ai", isClickable: true, bounds: "[300,280][500,380]" },
        { className: "TextView", text: "CodeReddit", isClickable: true, bounds: "[540,280][760,380]" },
        { className: "Button", text: "Quick Search", isClickable: true, bounds: "[80,460][980,550]" }
      ]
    };
  }

  private buildSettingsState(note: string): SimulatorDeviceState {
    return {
      ...this.state,
      activeScreenTitle: "System Settings",
      activePackage: "com.android.settings",
      lastGestureNote: note,
      nodes: [
        { className: "LinearLayout", text: "Network & Internet (Wi-Fi)", isClickable: true, bounds: "[40,210][1040,330]" },
        { className: "LinearLayout", text: "Connected Devices (Bluetooth)", isClickable: true, bounds: "[40,350][1040,470]" },
        { className: "LinearLayout", text: "Accessibility", isClickable: true, bounds: "[40,490][1040,610]" }
      ]
    };
  }

  private buildWifiState(note: string): SimulatorDeviceState {
    return {
      ...this.state,
      activeScreenTitle: "Network & Wi-Fi",
      activePackage: "com.android.settings",
      lastGestureNote: note,
      nodes: [
        {
          className: "Switch",
          text: `Toggle Wi-Fi (${this.state.wifiEnabled ? "ON" : "OFF"})`,
          isClickable: true,
          bounds: "[40,210][1040,320]"
        },
        { className: "TextView", text: "Icynigma-Lab-5G (Connected)", isClickable: true, bounds: "[40,350][1040,470]" }
      ]
    };
  }

  private buildBluetoothState(note: string): SimulatorDeviceState {
    return {
      ...this.state,
      activeScreenTitle: "Connected Devices",
      activePackage: "com.android.settings",
      lastGestureNote: note,
      nodes: [
        {
          className: "Switch",
          text: `Toggle Bluetooth (${this.state.bluetoothEnabled ? "ON" : "OFF"})`,
          isClickable: true,
          bounds: "[40,210][1040,320]"
        },
        { className: "TextView", text: "Studio Monitor BT", isClickable: true, bounds: "[40,350][1040,470]" }
      ]
    };
  }

  openApp(target: string): boolean {
    const q = target.toLowerCase();
    if (q.includes("wifi") || q.includes("wi-fi")) {
      this.state = this.buildWifiState(`Opened Wi-Fi settings`);
      return true;
    }
    if (q.includes("bluetooth")) {
      this.state = this.buildBluetoothState(`Opened Connected Devices`);
      return true;
    }
    if (q.includes("setting")) {
      this.state = this.buildSettingsState(`Opened System Settings`);
      return true;
    }
    this.state = this.buildHomeState(`Focused ${target || "Home"}`);
    return true;
  }

  clickByText(text: string): boolean {
    const q = text.toLowerCase();
    if (q.includes("toggle wi-fi") || q === "wi-fi" && this.state.activeScreenTitle === "Network & Wi-Fi") {
      this.state = { ...this.state, wifiEnabled: !this.state.wifiEnabled };
      this.state = this.buildWifiState(`Toggled Wi-Fi -> ${this.state.wifiEnabled ? "ON" : "OFF"}`);
      return true;
    }
    if (q.includes("wi-fi") || q.includes("wifi") || q.includes("network")) {
      this.state = this.buildWifiState(`Navigated to Network & Wi-Fi`);
      return true;
    }
    if (q.includes("toggle bluetooth")) {
      this.state = { ...this.state, bluetoothEnabled: !this.state.bluetoothEnabled };
      this.state = this.buildBluetoothState(`Toggled Bluetooth -> ${this.state.bluetoothEnabled ? "ON" : "OFF"}`);
      return true;
    }
    if (q.includes("bluetooth") || q.includes("connected")) {
      this.state = this.buildBluetoothState(`Navigated to Connected Devices`);
      return true;
    }
    if (q.includes("setting")) {
      this.state = this.buildSettingsState(`Tapped System Settings`);
      return true;
    }
    const found = this.state.nodes.find((n) => n.text.toLowerCase().includes(q));
    if (found) {
      this.state = { ...this.state, lastGestureNote: `Tapped "${found.text}"` };
      return true;
    }
    return false;
  }

  resetToHome(): SimulatorDeviceState {
    this.state = this.buildHomeState("Returned to Android Home");
    return this.state;
  }

  navigateBack(): SimulatorDeviceState {
    if (
      this.state.activeScreenTitle === "Network & Wi-Fi" ||
      this.state.activeScreenTitle === "Connected Devices"
    ) {
      this.state = this.buildSettingsState("Navigated Back -> System Settings");
    } else {
      this.state = this.buildHomeState("Navigated Back -> Android Home");
    }
    return this.state;
  }
}

export function buildDeterministicWebPlan(prompt: string): PlannedAction[] {
  const p = prompt.trim();
  const lower = p.toLowerCase();
  if (lower.includes("wi-fi") || lower.includes("wifi")) {
    return [
      { type: "OPEN_SETTINGS", target: "wifi", value: "", rationale: "Open Wi-Fi / Network panel" },
      { type: "CLICK_TEXT", target: "Toggle Wi-Fi", value: "", rationale: "Interact with Wi-Fi toggle" }
    ];
  }
  if (lower.includes("bluetooth")) {
    return [
      { type: "OPEN_SETTINGS", target: "bluetooth", value: "", rationale: "Open Connected Devices" },
      { type: "CLICK_TEXT", target: "Toggle Bluetooth", value: "", rationale: "Toggle Bluetooth state" }
    ];
  }
  if (lower.includes("setting") && !lower.includes("click")) {
    return [{ type: "OPEN_SETTINGS", target: "settings", value: "", rationale: "Open System Settings" }];
  }
  if (lower.startsWith("click ") || lower.startsWith("tap ")) {
    const target = p.slice(p.indexOf(" ") + 1).trim();
    return [{ type: "CLICK_TEXT", target, value: "", rationale: "Click matching UI element" }];
  }
  if (lower === "home" || lower.includes("go home")) {
    return [{ type: "PRESS_HOME", target: "", value: "", rationale: "Return to Home launcher" }];
  }
  if (lower === "back" || lower.includes("go back")) {
    return [{ type: "PRESS_BACK", target: "", value: "", rationale: "Navigate Back" }];
  }
  if (lower.startsWith("remember ")) {
    const fact = p.slice(p.indexOf(" ") + 1).trim();
    return [{ type: "GRAPH_REMEMBER", target: fact.slice(0, 40), value: fact, rationale: "Store fact in Graphify DB" }];
  }
  return [
    { type: "READ_SCREEN", target: "", value: "", rationale: "Inspect active simulator UI tree" },
    { type: "GRAPH_REMEMBER", target: p.slice(0, 40), value: p, rationale: "Persist automation intent to Graphify" }
  ];
}

export async function executeControlRoomTask(opts: {
  prompt: string;
  sourceApp: string;
  simulator: WebControlRoomSimulator;
  graphStore: ControlRoomGraphStore;
}): Promise<ControlRoomExecutionReport> {
  const { prompt, sourceApp, simulator, graphStore } = opts;
  const now = Date.now();
  const taskId = await graphStore.saveTask({
    prompt,
    sourceApp,
    routingEngine: "Pending",
    executionMode: "SIMULATOR",
    status: "RUNNING",
    stepsJson: "[]",
    summary: "",
    createdAt: now
  });

  const graphContext = await graphStore.buildGraphContextSummary(prompt);
  const actions = buildDeterministicWebPlan(prompt);
  const engineUsed = `Web Simulator Planner (Graph Context: ${graphContext.split("\n").length} lines)`;
  const stepLogs: string[] = [];
  let anySuccess = false;

  for (let i = 0; i < actions.length; i++) {
    const a = actions[i];
    let ok = false;
    switch (a.type) {
      case "OPEN_SETTINGS":
      case "OPEN_APP":
        ok = simulator.openApp(a.target || "Settings");
        break;
      case "CLICK_TEXT":
        ok = simulator.clickByText(a.target);
        break;
      case "PRESS_HOME":
        simulator.resetToHome();
        ok = true;
        break;
      case "PRESS_BACK":
        simulator.navigateBack();
        ok = true;
        break;
      case "GRAPH_REMEMBER":
        await graphStore.upsertNode({
          label: a.target || "Agent Observation",
          category: "FACT",
          propertiesJson: JSON.stringify({ note: a.value }),
          checkpointTag: "controlroom",
          updatedAt: Date.now()
        });
        ok = true;
        break;
      case "READ_SCREEN":
        ok = true;
        break;
    }
    if (ok) anySuccess = true;
    stepLogs.push(
      `Step ${i + 1} [${a.type}] target='${a.target}' value='${a.value}' -> ${ok ? "OK" : "NO_MATCH"} (${a.rationale})`
    );
  }

  const simState = simulator.getState();
  await graphStore.saveSnapshot({
    screenTitle: simState.activeScreenTitle,
    packageName: simState.activePackage,
    nodeCount: simState.nodes.length,
    nodesJson: JSON.stringify(simState.nodes),
    captureSource: "WEB_SIMULATOR",
    capturedAt: Date.now()
  });

  const status = anySuccess ? "SIMULATED" : "FAILED";
  const summary = `Mode: SIMULATOR • Screen: ${simState.activeScreenTitle}. Executed ${actions.length} step(s) (${simState.lastGestureNote}).`;

  await graphStore.saveTask({
    id: taskId,
    prompt,
    sourceApp,
    routingEngine: engineUsed,
    executionMode: "SIMULATOR",
    status,
    stepsJson: JSON.stringify(stepLogs),
    summary,
    createdAt: now,
    completedAt: Date.now()
  });

  const taskNodeId = await graphStore.upsertNode({
    label: prompt.slice(0, 48),
    category: "TASK",
    propertiesJson: JSON.stringify({ source: sourceApp, status, mode: "SIMULATOR" }),
    checkpointTag: "controlroom",
    updatedAt: Date.now()
  });
  const screenNodeId = await graphStore.upsertNode({
    label: simState.activeScreenTitle,
    category: "SCREEN",
    propertiesJson: JSON.stringify({ summary: summary.slice(0, 140) }),
    checkpointTag: "controlroom",
    updatedAt: Date.now()
  });
  await graphStore.insertEdge({
    fromNodeId: taskNodeId,
    toNodeId: screenNodeId,
    relation: status === "SIMULATED" ? "TARGETS" : "LEARNED",
    weight: 0.85,
    createdAt: Date.now()
  });

  return {
    taskId,
    prompt,
    engineUsed,
    status,
    stepLogs,
    summary
  };
}
