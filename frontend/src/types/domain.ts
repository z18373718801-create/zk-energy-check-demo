export type ObjectType = 'building' | 'enterprise'
export type EnergyType = 'electricity' | 'water' | 'gas'

export interface Customer {
  id: number
  name: string
  type: string
  region: string
  contact: string
  phone: string
  stage: string
  mode: string
}

export interface Building {
  id: number
  customerId: number
  customerName?: string
  name: string
  type: string
  area: number
  floors: number
  users: number
  openTime: string
  acType: string
  lightingType: string
  metering: boolean
  waterMeter: boolean
  score: number
  grade: string
}

export interface Enterprise {
  id: number
  customerId: number
  customerName?: string
  name: string
  industry: string
  product: string
  outputValue: number
  outputAmount: number
  area: number
  employees: number
  energyTypes: string[]
  keyDevices: string
  score: number
  grade: string
}

export interface Device {
  id: number
  name: string
  code: string
  type: string
  objectType: ObjectType
  objectId: number
  objectName?: string
  location: string
  communication: string
  status: string
}

export interface MeasurePoint {
  id: number
  name: string
  code: string
  deviceId: number
  deviceName?: string
  dataType: string
  unit: string
  energyType: string
  analysis: boolean
  check: boolean
}

export interface DiagnosisRule {
  code: string
  name: string
  category: string
  logic: string
  enabled: boolean
  threshold: string
}

export interface Alert {
  id: number
  code: string
  taskName: string
  type: string
  ruleCode: string
  objectName: string
  time: string
  level: string
  basis: string
  suggestion: string
  status: string
}

export interface CheckTask {
  id: number
  name: string
  objectType: ObjectType
  objectName: string
  startDate: string
  endDate: string
  qualityGrade: string
  score: number
  grade: string
  status: string
}

export interface ReportRecord {
  id: number
  name: string
  type: string
  objectName: string
  taskName: string
  engineer: string
  createdAt: string
  status: string
}

export interface ProjectSuggestion {
  id: number
  name: string
  sourceAlert: string
  objectName: string
  type: string
  measure: string
  investment: string
  potential: string
  partner: string
  mode: string
  priority: string
  status: string
}
