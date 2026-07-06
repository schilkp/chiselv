package chiselv

import chisel3._

class SimSOC(
    cpuFrequency:          Int,
    entryPoint:            Long,
    bitWidth:              Int = 32,
    instructionMemorySize: Int = 1 * 1024,
    dataMemorySize:        Int = 1 * 1024,
    memoryFile:            String = "",
    ramFile:               String = "",
    numGPIO:               Int = 8,
  ) extends Module {
  val io = IO(new Bundle {
    val GPIO0External   = new SimGPIO(numGPIO)
    val UART0SerialPort = new UARTSerialPort // UART0 serial port
    val rvfi            = new RVFIPort   // RVFI interface for tracing
  })

  // Instantiate and initialize the Instruction memory
  val instructionMemory = Module(new InstructionMemory(bitWidth, instructionMemorySize, memoryFile))
  instructionMemory.io.readAddr := 0.U

  // Instantiate and initialize the Data memory
  val dataMemory = Module(new DualPortRAM(bitWidth, dataMemorySize, ramFile))
  dataMemory.io.writeEnable  := false.B
  dataMemory.io.writeData    := 0.U
  dataMemory.io.readAddress  := 0.U
  dataMemory.io.writeAddress := 0.U
  dataMemory.io.dataSize     := 0.U
  dataMemory.io.writeMask    := 0.U

  // Instantiate and connect the UART
  val fifoLength  = 128
  val rxOverclock = 16
  val UART0       = Module(new Uart(fifoLength, rxOverclock))
  UART0.io.serialPort <> io.UART0SerialPort

  // Instantiate the Syscon Module
  val syscon = Module(new Syscon(32, cpuFrequency, numGPIO, entryPoint, instructionMemorySize, dataMemorySize))

  // Instantiate our core
  val core = Module(
    new RVFICPUWrapper(
      cpuFrequency,
      entryPoint,
      bitWidth,
      instructionMemorySize,
      dataMemorySize,
      numGPIO,
      simGPIO = true,
    )
  )

  core.rvfi <> io.rvfi;

  // Connect the core to the devices
  core.io.instructionMemPort <> instructionMemory.io
  core.io.dataMemPort <> dataMemory.io
  core.io.UART0Port <> UART0.io.dataPort
  core.io.SysconPort <> syscon.io
  if (numGPIO > 0) {
    core.io.GPIO0External <> io.GPIO0External
  }
}
