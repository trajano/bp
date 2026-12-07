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
import com.lepu.lepuble.databinding.FragmentAedBinding
import com.lepu.lepuble.ble.AedBleInterface
import com.lepu.lepuble.ble.Er1BleInterface
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.utils.HexString
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.AedViewModel
import com.lepu.lepuble.viewmodel.Er1ViewModel
import com.lepu.lepuble.viewmodel.MainViewModel


class AedFragment : Fragment() {

    private var _binding: FragmentAedBinding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface : AedBleInterface

    private val model: AedViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bleInterface = AedBleInterface()
        bleInterface.setViewModel(model)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentAedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initView()
    }

    private fun initView() {
        binding.sendCmd.setOnClickListener {
            bleInterface.configSerial(
                binding.adultF.text.toString().toInt(),
                binding.adultS.text.toString().toInt(),
                binding.adultT.text.toString().toInt(),
                binding.childF.text.toString().toInt(),
                binding.childS.text.toString().toInt(),
                binding.childT.text.toString().toInt()
            )
        }
    }

    @SuppressLint("UseRequireInsteadOfGet")
    private fun connect(b: Bluetooth) {
        this@AedFragment.context?.let { bleInterface.connect(it, b.device) }
    }

    @ExperimentalUnsignedTypes
    private fun addLiveDataObserver() {
        activityModel.er1DeviceName.observe(viewLifecycleOwner, {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = it
            }
        })


        model.aed.observe(viewLifecycleOwner, {
            binding.deviceSn.text = "SN：${it.sn}"
        })

        model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                binding.batteryLeftDuration.visibility = View.VISIBLE
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.batteryLeftDuration.visibility = View.INVISIBLE
            }
        })

        model.battery.observe(viewLifecycleOwner, {
            binding.battery.setImageLevel(it)
        })

        model.speed.observe(viewLifecycleOwner, {
            binding.speed.text = "$it kb/s"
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

    companion object {
        @JvmStatic
        fun newInstance() = AedFragment()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
