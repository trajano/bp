package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentMonitorBinding
import com.lepu.lepuble.ble.MonitorBleInterface
import com.lepu.lepuble.ble.cmd.MonitorRtData
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.MainViewModel
import com.lepu.lepuble.viewmodel.MonitorViewModel

class MonitorFragment : Fragment() {

    private var _binding: FragmentMonitorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val model: MonitorViewModel by viewModels()
    private lateinit var bleInterface: MonitorBleInterface
    private val activityModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bleInterface = MonitorBleInterface()
        bleInterface.setViewModel(model)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentMonitorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initView()
    }

    @ExperimentalUnsignedTypes
    private fun initView() {}

    @SuppressLint("UseRequireInsteadOfGet")
    private fun connect(b: Bluetooth) {
        this@MonitorFragment.context?.let { bleInterface.connect(it, b.device) }
    }

    private fun addLiveDataObserver() {
        model.deviceName.observe(viewLifecycleOwner) {
            binding.deviceSn.text = it
        }

        model.connect.observe(viewLifecycleOwner) {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                binding.battery.visibility = View.VISIBLE
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.battery.visibility = View.INVISIBLE
            }
        }

        model.hr.observe(viewLifecycleOwner) {
            binding.hr.text = if (it == 255) {
                "HR: --"
            } else {
                "HR: $it"
            }
        }

        model.pr.observe(viewLifecycleOwner) {
            binding.pr.text = if (it == 255) {
                "PR: --"
            } else {
                "PR: $it"
            }
        }

        model.spo2.observe(viewLifecycleOwner) {
            binding.spo2.text = if (it == 0) {
                "SpO2: --"
            } else {
                "SpO2: $it"
            }
        }

        model.pi.observe(viewLifecycleOwner) {
            binding.pi.text = "PI: ${it/10.0f}"
        }

        model.battery.observe(viewLifecycleOwner) {
            binding.battery.setImageLevel(it)
        }

    }

    private fun addLiveEventObserver() {
        LiveEventBus.get(EventMsgConst.EventDeviceChoosen)
            .observe(viewLifecycleOwner) {
                connect(it as Bluetooth)
            }

        LiveEventBus.get(EventMsgConst.EventMonitorRtdata)
            .observe(viewLifecycleOwner) {
                (it as MonitorRtData).apply {
                    model.battery.value = this.battery

                    model.hr.value = this.hr
                    model.pr.value = this.pr
                    model.spo2.value = this.spo2
                    model.pi.value = this.pi
                }
            }
    }

    companion object {

        @JvmStatic
        fun newInstance() = MonitorFragment()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
