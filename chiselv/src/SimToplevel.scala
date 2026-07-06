package chiselv

import chisel3._
import circt.stage.ChiselStage
import mainargs.{Leftover, ParserForMethods, arg, main}

// Project Top level
class SimToplevel extends Module {
  val bitWidth              = 32
  val instructionMemorySize = 64 * 1024
  val dataMemorySize        = 64 * 1024
  val numGPIO               = 8

  val io = FlatIO(new Bundle {
    val UART0 = new UARTSerialPort   // UART 0
    val GPIO0 = new SimGPIO(numGPIO) // GPIO 0
    val rvfi  = new RVFIPort     // RVFI interface for tracing
  })

  val SOC =
    Module(
      new SimSOC(
        cpuFrequency          = 1000000,
        entryPoint            = 0x00000000,
        bitWidth              = bitWidth,
        instructionMemorySize = instructionMemorySize,
        dataMemorySize        = dataMemorySize,
        memoryFile            = "progload.mem",
        ramFile               = "progload-RAM.mem",
        numGPIO               = numGPIO,
      )
    )

  // Connect IO
  io.GPIO0 <> SOC.io.GPIO0External
  io.UART0 <> SOC.io.UART0SerialPort
  io.rvfi <> SOC.io.rvfi
}
// The Main object extending SimToplevel to generate the Verilog/FIR code
object SimToplevel {
  @main
  def run(
      // Parse command line arguments and extract required parameters
      @arg(short = 'f', doc = "Generate fir") genChhirtl:    Boolean = false,
      @arg(short = 'c', doc = "Chisel arguments") chiselArgs: Leftover[String],
    ) = if (genChhirtl) {
    // Generate CHHIRTL
    ChiselStage.emitCHIRRTLFile(
      new SimToplevel(),
      chiselArgs.value.toArray,
    )
  } else {
    // Generate SystemVerilog
    ChiselStage.emitSystemVerilogFile(
      new SimToplevel(),
      chiselArgs.value.toArray,
      Array(
        // Removes debug information from the generated Verilog
        "--strip-debug-info",
        // Disables reg and memory randomization on initialization
        "--disable-all-randomization",
        // Creates memories with write masks in a single reg. Ref. https://github.com/llvm/circt/pull/4275
        "--lower-memories",
        // Avoids "unexpected TOK_AUTOMATIC" errors in Yosys. Ref. https://github.com/llvm/circt/issues/4751
        "--lowering-options=disallowLocalVariables,disallowPackedArrays",
      ),
    )
  }

  def main(args: Array[String]): Unit =
    ParserForMethods(this).runOrExit(args.toIndexedSeq)
}
