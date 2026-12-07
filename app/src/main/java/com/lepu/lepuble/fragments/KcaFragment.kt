package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.blankj.utilcode.util.LogUtils
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentKcaBinding
import com.lepu.lepuble.ble.KcaBleInterface
import com.lepu.lepuble.ble.OxyBleInterface
import com.lepu.lepuble.ble.cmd.KcaBleCmd
import com.lepu.lepuble.ble.cmd.KcaBleResponse
import com.lepu.lepuble.ble.obj.KcaBpConfig
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.KcaViewModel
import com.lepu.lepuble.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

private const val ARG_KCA_DEVICE = "kca_device"

class KcaFragment : Fragment() {

    private var _binding: FragmentKcaBinding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: KcaBleInterface

    private val model: KcaViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    private var device: Bluetooth? = null

    private var bpResult: KcaBleResponse.KcaBpResult? = null
    private var kcaConfig: KcaBpConfig.MeasureConfig? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bleInterface = KcaBleInterface()
        bleInterface.setViewModel(model)
        initVars()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentKcaBinding.inflate(inflater, container, false)

        binding.actionMeasureConfig.setOnClickListener {
//            val i = Intent(activity, KcaConfigActivity::class.java)
//            i.putExtra("kca_measure_config", kcaConfig)
//            startActivity(i)
        }

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
    }

    private fun initVars() {
        kcaConfig = KcaBpConfig.MeasureConfig(null)
    }

    // KcaViewModel
    private fun addLiveDataObserver(){

        activityModel.kcaDeviceName.observe(viewLifecycleOwner, {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = "SN：$it"
            }
        })
//        activityModel.kcaBluetooth.observe(viewLifecycleOwner, {
//            connect(it)
//        })

        model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                binding.battery.visibility = View.VISIBLE
                binding.batteryLeftDuration.visibility = View.VISIBLE
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.battery.visibility = View.INVISIBLE
                binding.batteryLeftDuration.visibility = View.INVISIBLE
                clearVar()
            }
        })

        model.battery.observe(viewLifecycleOwner, {
            binding.battery.setImageLevel(it)
        })

//        model.device.observe(viewLifecycleOwner, deviceObserver)
        model.measureState.observe(viewLifecycleOwner, {
            when(it) {
                KcaBleCmd.KEY_MEASURE_START -> {
                    binding.measureTime.text = "?"
                    binding.tvSys.text = "?"
                    binding.tvDia.text = "?"
                    binding.tvAvg.text = "?"
                    binding.tvPr.text = "?"
                }
                KcaBleCmd.KEY_MEASURING -> {
                    binding.measureTime.text = ""
                    binding.tvDia.text = ""
                    binding.tvAvg.text = ""
                    binding.tvPr.text = ""
                }
                KcaBleCmd.KEY_MEASURE_RESULT -> {

                }
            }
        })
        model.rtBp.observe(viewLifecycleOwner, {
            binding.tvSys.text = it.toString()
        })
        model.bpResult.observe(viewLifecycleOwner, {
            val time = Calendar.getInstance().time
            val f = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
            binding.measureTime.text = f.format(it.date)
            binding.tvSys.text = it.sys.toString()
            binding.tvDia.text = it.dia.toString()
            binding.tvAvg.text = ((it.sys + it.dia)/2).toString()
            binding.tvPr.text = it.pr.toString()
        })
    }


    private fun clearVar() {
//        activityModel.kcaDeviceName.value = null
//        model.battery.value = 0

        bpResult?.apply {
            model.bpResult.value = this
        }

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

    @SuppressLint("UseRequireInsteadOfGet")
    private fun connect(b: Bluetooth) {
        this@KcaFragment.context?.let { bleInterface.connect(it, b.device) }
    }



    companion object {
        @JvmStatic
        fun newInstance(device: Bluetooth) =
            KcaFragment().apply {

                arguments = Bundle().apply {
                    putParcelable(ARG_KCA_DEVICE, device)
                }
            }

        @JvmStatic
        fun newInstance() = KcaFragment()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
