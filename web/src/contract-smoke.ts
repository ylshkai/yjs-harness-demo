import type { paths as vehiclePaths } from "./api/vehicle.generated";
import type { paths as terminalPaths } from "./api/terminal.generated";

type VehicleDetail =
  vehiclePaths["/api/v1/vehicles/{vin}"]["get"]["responses"][200]["content"]["application/json"];
type VehiclePage =
  vehiclePaths["/api/v1/vehicles"]["get"]["responses"][200]["content"]["application/json"];
type TerminalPage =
  terminalPaths["/api/v1/terminals"]["get"]["responses"][200]["content"]["application/json"];
type CreateVehicleRequest =
  vehiclePaths["/api/v1/vehicles/{vin}"]["put"]["requestBody"]["content"]["application/json"];
type CreateVehicleResponse =
  vehiclePaths["/api/v1/vehicles/{vin}"]["put"]["responses"][201]["content"]["application/json"];

const vehicleDetail: VehicleDetail = {
  code: "0",
  message: "ok",
  traceId: "contract-smoke",
  timestamp: "2026-12-08T10:00:00Z",
  data: {
    id: 3,
    vin: "VIN-DEMO-0003",
    machineCode: "MC-0003",
    model: "牵引车 49T",
    saleStatus: "SOLD",
    serviceStatus: "HAS_OPENED",
    terminalCode: "T-1003",
    terminalBindStatus: "BOUND",
    onlineStatus: 1,
    updatedAt: "2026-12-08T10:00:00Z",
  },
};

const vehiclePage: VehiclePage = {
  code: "0",
  message: "ok",
  traceId: "contract-smoke",
  timestamp: "2026-12-08T10:00:00Z",
  data: {
    content: [vehicleDetail.data],
    total: 1,
    page: 0,
    size: 20,
  },
};

const terminalPage: TerminalPage = {
  code: "0",
  message: "ok",
  traceId: "contract-smoke",
  timestamp: "2026-12-08T10:00:00Z",
  data: {
    content: [
      {
        id: 1,
        code: "T-1001",
        simCode: "8986000000001001",
        model: "JT808-4G",
        protocol: "GB6",
        status: "AVAILABLE",
        vehicleVin: null,
        bindVehicleStatus: 0,
        updatedAt: "2026-12-08T10:00:00Z",
      },
    ],
    total: 1,
    page: 0,
    size: 20,
  },
};

const createRequest: CreateVehicleRequest = {
  machineCode: "MC-0005",
  model: "轻卡 4.5T",
  saleStatus: "SOLD",
  serviceStatus: "NOT_OPEN",
};

const createResponse: CreateVehicleResponse = {
  code: "0",
  message: "ok",
  traceId: "contract-smoke",
  timestamp: "2026-12-09T10:00:00Z",
  data: {
    id: 5,
    vin: "VIN-DEMO-0005",
    machineCode: "MC-0005",
    model: "轻卡 4.5T",
    saleStatus: "SOLD",
    serviceStatus: "NOT_OPEN",
    terminalCode: null,
    terminalBindStatus: "UNBOUND",
    onlineStatus: 0,
    updatedAt: "2026-12-09T10:00:00Z",
  },
};

// If the contract renames terminalCode or changes its nullability, this file
// stops type-checking before the backend change can merge.
export const contractSmoke = {
  vin: vehicleDetail.data.vin,
  terminalCode: vehicleDetail.data.terminalCode,
  bindStatus: vehicleDetail.data.terminalBindStatus,
  firstVehicle: vehiclePage.data.content[0]?.vin,
  firstTerminal: terminalPage.data.content[0]?.code,
  createMachineCode: createRequest.machineCode,
  createdVin: createResponse.data.vin,
} as const;
