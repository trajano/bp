package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentO2Binding
import com.lepu.lepuble.ble.OxyBleInterface
import com.lepu.lepuble.ble.obj.OxyDataController
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.utils.HexString
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.MainViewModel
import com.lepu.lepuble.viewmodel.OxyViewModel
import com.lepu.lepuble.views.OxyView
import kotlin.math.floor

private const val ARG_OXY_DEVICE = "oxy_device"

class OxyFragment : Fragment() {

    private var _binding: FragmentO2Binding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: OxyBleInterface
    private val model: OxyViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    private lateinit var oxyView: OxyView
    private lateinit var viewOxyView: RelativeLayout

    /**
     * rt wave
     */
    private val waveHandler = Handler()

    inner class WaveTask : Runnable {
        override fun run() {
            if (!runWave) {
                return
            }

            val interval: Int = if (OxyDataController.dataRec.size > 250) {
                30
            } else if (OxyDataController.dataRec.size > 150) {
                35
            } else if (OxyDataController.dataRec.size > 75) {
                40
            } else {
                45
            }

            waveHandler.postDelayed(this, interval.toLong())
//            LogUtils.d("DataRec: ${OxyDataController.dataRec.size}, delayed $interval")

            val temp = OxyDataController.draw(5)
            model.dataSrc.value = OxyDataController.feed(model.dataSrc.value, temp)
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
        OxyDataController.clear()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
//        arguments?.let {
//            device = it.getParcelable(ARG_OXY_DEVICE)
//            LogUtils.d("instance: ${device?.name}")
//            connect()
//        }
        bleInterface = OxyBleInterface()
        bleInterface.setViewModel(model)
        bleInterface.setMainVM(activityModel)

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentO2Binding.inflate(inflater, container, false)

        viewOxyView = binding.root.findViewById(R.id.oxi_view)
        val currentBinding = binding
        viewOxyView.post {
            if (_binding === currentBinding) initOxyView()
        }

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initUI()
    }

    private fun initOxyView() {
        // cal screen
        val dm =resources.displayMetrics
        val index = floor(viewOxyView.width / dm.xdpi * 25.4 / 25 * 125).toInt()
        OxyDataController.maxIndex = index

        val mm2px = 25.4f / dm.xdpi
        OxyDataController.mm2px = mm2px

//        LogUtils.d("max index: $index", "mm2px: $mm2px")

        viewOxyView.measure(0, 0)
        oxyView = OxyView(context)
        viewOxyView.addView(oxyView)

        model.dataSrc.value = OxyDataController.iniDataSrc(index)

        oxyView.visibility = View.GONE
    }

    private fun initUI() {
        binding.getRtData.setOnClickListener {
            bleInterface.runRtTask()
        }

        binding.downloadFile.setOnClickListener {
            model.info.value?.apply {
                bleInterface.downloadFiles(this)
            }
        }
    }

    private fun addLiveDataObserver() {

        activityModel.oxyDeviceName.observe(viewLifecycleOwner) {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = it
            }
        }

        model.dataSrc.observe(viewLifecycleOwner) {
            if (this::oxyView.isInitialized) {
                oxyView.setDataSrc(it)
                oxyView.invalidate()
            }
        }

        model.info.observe(viewLifecycleOwner) {
            binding.deviceSn.text = "SN：${it.sn}"
        }

        model.connect.observe(viewLifecycleOwner) {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                oxyView.visibility = View.VISIBLE
                binding.battery.visibility = View.VISIBLE
                binding.batteryLeftDuration.visibility = View.VISIBLE
                startWave()
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                oxyView.visibility = View.INVISIBLE
                binding.battery.visibility = View.INVISIBLE
                binding.batteryLeftDuration.visibility = View.INVISIBLE
                stopWave()
            }
        }

        model.battery.observe(viewLifecycleOwner) {
            binding.battery.setImageLevel(it)
        }

        model.pr.observe(viewLifecycleOwner) {
            if (it == 0) {
                binding.tvPr.text = "?"
            } else {
                binding.tvPr.text = it.toString()
            }
        }
        model.spo2.observe(viewLifecycleOwner) {
            if (it == 0) {
                binding.tvOxy.text = "?"
            } else {
                binding.tvOxy.text = it.toString()
            }
        }
//        model.pi.observe(viewLifecycleOwner, {
//            if (it == 0.0f) {
//                tv_pi.text = "?"
//                tv_pi.visibility = View.INVISIBLE
//            } else {
//                tv_pi.text = it.toString()
//                tv_pi.visibility = View.VISIBLE
//            }
//        })
    }



    private fun addLiveEventObserver() {
        LiveEventBus.get(EventMsgConst.EventDeviceChoosen)
                .observe(viewLifecycleOwner) {
                    connect(it as Bluetooth)
                }

        LiveEventBus.get(EventMsgConst.EventMsgSendCmd)
            .observe(viewLifecycleOwner) {
                bleInterface.sendCmd(HexString.hexToBytes(it as String))
            }
    }

    @SuppressLint("UseRequireInsteadOfGet")
    private fun connect(b: Bluetooth) {
        this@OxyFragment.context?.let { bleInterface.connect(it, b.device) }
    }

    companion object {
        @JvmStatic
        fun newInstance(b: Bluetooth) =
            OxyFragment().apply {
                arguments = Bundle().apply {
                    putParcelable(ARG_OXY_DEVICE, b)
                }
            }

        @JvmStatic
        fun newInstance() = OxyFragment()
    }

    override fun onDestroyView() {
        if (runWave) stopWave()
        super.onDestroyView()
        _binding = null
    }
}
