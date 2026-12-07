package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentS1Binding
import com.lepu.lepuble.ble.S1BleInterface
import com.lepu.lepuble.ble.obj.Er1DataController
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.MainViewModel
import com.lepu.lepuble.viewmodel.S1ViewModel
import com.lepu.lepuble.views.EcgBkg
import com.lepu.lepuble.views.EcgView
import java.text.SimpleDateFormat
import kotlin.math.floor


class S1Fragment : Fragment() {

    private var _binding: FragmentS1Binding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: S1BleInterface

    private val s1Model: S1ViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    private lateinit var ecgBkg: EcgBkg
    private lateinit var ecgView: EcgView

    private lateinit var viewEcgBkg: RelativeLayout
    private lateinit var viewEcgView: RelativeLayout

    private var device: Bluetooth? = null


    /**
     * rt wave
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

            val temp = Er1DataController.draw(5)
            s1Model.dataSrc.value = Er1DataController.feed(s1Model.dataSrc.value, temp)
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
//        arguments?.let {
//            device = it.getParcelable(ARG_ER1_DEVICE)
//            LogUtils.d("instance: ${device?.name}")
//            connect()
//        }
        bleInterface = S1BleInterface()
        bleInterface.setViewModel(s1Model)
    }

    override fun onCreateView(
            inflater: LayoutInflater, container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentS1Binding.inflate(inflater, container, false)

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
    }

    @ExperimentalUnsignedTypes
    private fun initView() {
//        get_file_list.setOnClickListener {
//            bleInterface.getFileList()
//        }
//
//        /**
//         * 默认下载第一条数据
//         */
//        download_file.setOnClickListener {
//            if (bleInterface.fileList == null || bleInterface.fileList!!.size == 0) {
//                Toast.makeText(activity, "please get file list at first or file list is null", Toast.LENGTH_SHORT).show()
//            } else {
//                val name = bleInterface.fileList!!.fileList[0]
//                bleInterface.downloadFile(name)
//            }
//
//        }
//
//        get_rt_data.setOnClickListener {
//            bleInterface.runRtTask()
//            startWave()
//        }
    }

    private fun initEcgView() {
        // cal screen
        val dm =resources.displayMetrics
        val index = floor(viewEcgBkg.width / dm.xdpi * 25.4 / 25 * 125).toInt()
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
    private fun addLiveDataObserver(){

        activityModel.er1DeviceName.observe(viewLifecycleOwner, {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = it
            }
        })

        s1Model.dataSrc.observe(viewLifecycleOwner, {
            if (this::ecgView.isInitialized) {
                ecgView.setDataSrc(it)
                ecgView.invalidate()
            }
        })

        s1Model.er1.observe(viewLifecycleOwner, {
            binding.deviceSn.text = "SN：${it.sn}"
        })

        s1Model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                binding.ecgView.visibility = View.VISIBLE
                binding.battery.visibility = View.VISIBLE
                binding.batteryLeftDuration.visibility = View.VISIBLE
                startWave()
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.ecgView.visibility = View.INVISIBLE
                binding.battery.visibility = View.INVISIBLE
                binding.batteryLeftDuration.visibility = View.INVISIBLE
                stopWave()
            }
        })

        s1Model.duration.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.measureDuration.text = "?"
                binding.startAt.text = "?"
            } else {
                val day = it/60/60/24
                val hour = it/60/60 % 24
                val minute = it/60 % 60

                val start = System.currentTimeMillis() - it*1000
                binding.startAt.text = SimpleDateFormat("yyyy/MM/dd HH:mm").format(start)
                if (day != 0) {
                    binding.measureDuration.text = "$day d $hour h $minute min"
                } else {
                    binding.measureDuration.text = "$hour h $minute min"
                }
            }
        })

        s1Model.battery.observe(viewLifecycleOwner, {
            binding.battery.setImageLevel(it)
        })

        s1Model.hr.observe(viewLifecycleOwner, {
            if (it == 0) {
                binding.hr.text = "?"
            } else {
                binding.hr.text = it.toString()
            }
        })

        s1Model.weight.observe(viewLifecycleOwner, {
            binding.weight.text = it.toString()
        })
        s1Model.unit.observe(viewLifecycleOwner,{
            binding.unit.text = it.toString()
        })
        s1Model.resistance.observe(viewLifecycleOwner, {
            binding.resistance.text = it.toString()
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
    }

    private fun connect(b: Bluetooth) {
        this@S1Fragment.context?.let { bleInterface.connect(it, b.device) }
    }

    companion object {

        @JvmStatic
        fun newInstance() = S1Fragment()
    }

    override fun onDestroyView() {
        if (runWave) stopWave()
        super.onDestroyView()
        _binding = null
    }
}
