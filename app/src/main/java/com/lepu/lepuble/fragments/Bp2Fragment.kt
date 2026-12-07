package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import androidx.fragment.app.Fragment
import androidx.appcompat.app.AlertDialog
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentBp2Binding
import com.lepu.lepuble.ble.Bp2BleInterface
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_BP_MEASURE_END
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_BP_MEASURING
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_CHARGE
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_ECG_MEASURE_END
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_ECG_MEASURING
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_MEMERY
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_READY
import com.lepu.lepuble.ble.cmd.Bp2Response.STATUS_SLEEP
import com.lepu.lepuble.ble.obj.Er1DataController
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.utils.HexString
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.Bp2ViewModel
import com.lepu.lepuble.viewmodel.MainViewModel
import com.lepu.lepuble.views.EcgBkg
import com.lepu.lepuble.views.EcgView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor


class Bp2Fragment : Fragment() {

    private var _binding: FragmentBp2Binding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: Bp2BleInterface

    private val model: Bp2ViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    private lateinit var ecgBkg: EcgBkg
    private lateinit var ecgView: EcgView

    private lateinit var viewEcgBkg: RelativeLayout
    private lateinit var viewEcgView: RelativeLayout

    private var device: Bluetooth? = null

    /**
     * rt ecg wave
     */
    private val waveHandler = Handler()

    inner class WaveTask : Runnable {
        override fun run() {
            if (!runWave) {
                return
            }

            val interval: Int = when {
                Er1DataController.dataRec.size > 250 -> {
                    30
                }
                Er1DataController.dataRec.size > 150 -> {
                    35
                }
                Er1DataController.dataRec.size > 75 -> {
                    40
                }
                else -> {
                    45
                }
            }

            waveHandler.postDelayed(this, interval.toLong())
//            LogUtils.d("DataRec: ${Er1DataController.dataRec.size}, delayed $interval")

            val temp = Er1DataController.draw(5*Er1DataController.speed)
            model.dataSrc.value = Er1DataController.feed(model.dataSrc.value, temp)
        }
    }

    private var runWave = false
    private fun startWave() {
        if (runWave) {
            return
        }
        runWave = true
        waveHandler.post(WaveTask())
    }

    private fun stopWave() {
        runWave = false
        Er1DataController.clear()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bleInterface = Bp2BleInterface()
        bleInterface.setViewModel(model)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentBp2Binding.inflate(inflater, container, false)

        // add view
        viewEcgBkg = binding.root.findViewById<RelativeLayout>(R.id.ecg_bkg)
        viewEcgView = binding.root.findViewById<RelativeLayout>(R.id.ecg_view)

        val currentBinding = binding
        viewEcgBkg.post {
            if (_binding === currentBinding) initEcgView()
        }

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initView()
        model.isNexus.observe(viewLifecycleOwner) { isNexus ->
            binding.getFileList.setText(if (isNexus) R.string.bp2_nexus_read_history else R.string.download_files)
            binding.getFileList.isEnabled = !isNexus || model.nexusProtocolReady.value == true
            binding.downloadFile.setText(if (isNexus) R.string.bp2_nexus_view_history else R.string.download_file)
            binding.downloadFile.isEnabled = !isNexus || !model.nexusHistory.value.isNullOrEmpty()
            binding.getRtData.isEnabled = !isNexus
        }
        model.nexusSerialNumber.observe(viewLifecycleOwner) {
            if (it.isNotEmpty() && model.isNexus.value == true) {
                binding.deviceSn.text = getString(R.string.bp2_serial_number, it)
            }
        }
        model.nexusProtocolReady.observe(viewLifecycleOwner) {
            if (model.isNexus.value == true) {
                binding.getFileList.isEnabled = it
                if (it) binding.status.setText(R.string.bp2_nexus_protocol_ready)
            }
        }
        model.nexusHistory.observe(viewLifecycleOwner) { readings ->
            if (model.isNexus.value == true) {
                binding.downloadFile.isEnabled = readings.isNotEmpty()
                binding.downloadFile.text = if (readings.isEmpty()) getString(R.string.bp2_nexus_view_history)
                else getString(R.string.bp2_nexus_history_count, readings.size)
            }
        }
    }

    @ExperimentalUnsignedTypes
    private fun initView() {
        binding.getFileList.setOnClickListener {
            bleInterface.getFileList()
        }
        binding.downloadFile.setOnClickListener {
            if (model.isNexus.value == true) showNexusHistory()
        }

        /**
         * 默认下载第一条数据
         */
//        download_file.setOnClickListener {
//            if (bleInterface.fileList == null || bleInterface.fileList!!.size == 0) {
//                Toast.makeText(activity, "please get file list at first or file list is null", Toast.LENGTH_SHORT).show()
//            } else {
//                val name = bleInterface.fileList!!.fileList[0]
//                bleInterface.downloadFile(name)
//            }
//
//        }

        binding.getRtData.setOnClickListener {
            bleInterface.runRtTask()
            startWave()
        }
    }

    private fun showNexusHistory() {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).apply {
            // The monitor stores local clock time with no zone offset.
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val epoch2010 = 1_262_304_000L
        val rows = model.nexusHistory.value.orEmpty().sortedByDescending { it.secondsSince2010 }.map {
            val date = dateFormat.format(Date((epoch2010 + it.secondsSince2010) * 1000))
            getString(R.string.bp2_nexus_history_row, date, it.userSlot, it.systolic, it.diastolic, it.mean, it.pulse)
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.bp2_nexus_view_history)
            .setItems(rows.toTypedArray(), null)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun initEcgView() {
        val sampleRate = 250
        Er1DataController.speed = 2
        // cal screen
        val dm =resources.displayMetrics
        val index = floor(viewEcgBkg.width / dm.xdpi * 25.4 / 25 * sampleRate).toInt()
        Er1DataController.maxIndex = index

        val mm2px = 25.4f / dm.xdpi
        Er1DataController.mm2px = mm2px

//        LogUtils.d("max index: $index", "mm2px: $mm2px")

        viewEcgBkg.measure(0, 0)
        ecgBkg = EcgBkg(context)
        viewEcgBkg.addView(ecgBkg)

        viewEcgView.measure(0, 0)
        ecgView = EcgView(context)
        viewEcgView.addView(ecgView)

        binding.ecgView.visibility = View.GONE
    }

    // Er1ViewModel
    @OptIn(ExperimentalUnsignedTypes::class)
    private fun addLiveDataObserver(){

        activityModel.er1DeviceName.observe(viewLifecycleOwner) {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = it
            }
        }

        model.dataSrc.observe(viewLifecycleOwner) {
            if (this::ecgView.isInitialized) {
                ecgView.setDataSrc(it)
                ecgView.invalidate()
            }
        }

        model.bp2.observe(viewLifecycleOwner, {
            binding.deviceSn.text = "SN：${it.sn}"
        })

        model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                if (model.isNexus.value == true) {
                    binding.status.setText(
                        if (model.nexusProtocolReady.value == true) R.string.bp2_nexus_protocol_ready
                        else R.string.bp2_nexus_connected
                    )
                } else {
                    binding.ecgView.visibility = View.VISIBLE
                    binding.battery.visibility = View.VISIBLE
                    binding.batteryLeftDuration.visibility = View.VISIBLE
                }
            } else {
                if (model.isNexus.value == true) binding.status.setText(R.string.bp2_nexus_disconnected)
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.ecgView.visibility = View.INVISIBLE
                binding.battery.visibility = View.INVISIBLE
                binding.batteryLeftDuration.visibility = View.INVISIBLE
                stopWave()
            }
        })

        model.status.observe(viewLifecycleOwner, {
            when(it) {
                STATUS_SLEEP -> binding.status.text = "STATUS_SLEEP"
                STATUS_MEMERY -> binding.status.text = "STATUS_SLEEP"
                STATUS_CHARGE -> binding.status.text = "STATUS_CHARGE"
                STATUS_READY -> binding.status.text = "STATUS_READY"
                STATUS_BP_MEASURING -> binding.status.text = "STATUS_BP_MEASURING"
                STATUS_BP_MEASURE_END -> binding.status.text = "STATUS_BP_MEASURE_END"
                STATUS_ECG_MEASURING -> binding.status.text = "STATUS_ECG_MEASURING"
                STATUS_ECG_MEASURE_END -> binding.status.text = "STATUS_ECG_MEASURE_END"
            }
        })

        model.duration.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.measureDuration.text = "?"
                binding.startAt.text = "?"
            } else {
                binding.measureDuration.text = "$it s"

//                val day = it/60/60/24
//                val hour = it/60/60 % 24
//                val minute = it/60 % 60
//
//                val start = System.currentTimeMillis() - it*1000
//                start_at.text = SimpleDateFormat("yyyy/MM/dd HH:mm").format(start)
//                if (day != 0) {
//                    measure_duration.text = "$day 天 $hour 小时 $minute 分钟"
//                } else {
//                    measure_duration.text = "$hour 小时 $minute 分钟"
//                }
            }
        })

        model.pr.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.tvPr.text = "?"
            } else {
                binding.tvPr.text = it.toString()
            }
        })

        model.sys.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.tvSys.text = "?"
            } else {
                binding.tvSys.text = it.toString()
            }
        })

        model.dia.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.tvDia.text = "?"
            } else {
                binding.tvDia.text = it.toString()
            }
        })

        model.mean.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.tvMean.text = "?"
            } else {
                binding.tvMean.text = it.toString()
            }
        })

        model.battery.observe(viewLifecycleOwner, {
            binding.battery.setImageLevel(it)
        })

        model.hr.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.hr.text = "?"
            } else {
                binding.hr.text = it.toString()
            }
        })
    }


    /**
     * observe LiveDataBus
     * receive from KcaBleInterface
     * 考虑直接从interface来控制，不需要所有的都传递
     */
    private fun addLiveEventObserver() {
        LiveEventBus.get(EventMsgConst.EventDeviceChoosen)
            .observe(viewLifecycleOwner, {
                connect(it as Bluetooth)
            })

        LiveEventBus.get(EventMsgConst.EventMsgSendCmd)
            .observe(viewLifecycleOwner, {
                bleInterface.sendCmd(HexString.hexToBytes(it as String))
            })
    }

    @SuppressLint("UseRequireInsteadOfGet")
    private fun connect(b: Bluetooth) {
        this@Bp2Fragment.context?.let { bleInterface.connect(it, b.device) }
    }

    companion object {

        @JvmStatic
        fun newInstance() = Bp2Fragment()
    }

    override fun onDestroyView() {
        if (runWave) stopWave()
        super.onDestroyView()
        _binding = null
    }
}
