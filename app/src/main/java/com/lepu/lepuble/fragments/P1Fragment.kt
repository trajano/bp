package com.lepu.lepuble.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentP1Binding
import com.lepu.lepuble.ble.P1BleInterface
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.MainViewModel
import com.lepu.lepuble.viewmodel.P1ViewModel

class P1Fragment : Fragment() {

    private var _binding: FragmentP1Binding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: P1BleInterface

    private val model: P1ViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bleInterface = P1BleInterface()
        bleInterface.setViewModel(model)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentP1Binding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initView()
    }

    private fun initView() {
        binding.power.setOnClickListener {
            if (model.power.value == null) {
                model.power.value = false
            }
            model.power.value?.apply {
                model.power.value = !this
                bleInterface.turnOn(!this)
            }
        }

        binding.mode1.setOnClickListener { bleInterface.changeMode(0) }
        binding.mode2.setOnClickListener { bleInterface.changeMode(1) }
        binding.mode3.setOnClickListener { bleInterface.changeMode(2) }
        binding.mode4.setOnClickListener { bleInterface.changeMode(3) }
        binding.mode5.setOnClickListener { bleInterface.changeMode(4) }

        binding.strength.addOnChangeListener { slider, value, fromUser ->
            bleInterface.changeStrength(value.toInt())
        }

        binding.heat.setOnClickListener {
            if (model.heat.value == null)
                model.heat.value = false

            model.heat.value?.apply {
                model.heat.value = !this
                bleInterface.setHeat(!this)
            }
        }

        binding.duration.addOnChangeListener { slider, value, fromUser ->
            bleInterface.setDuration((3-value/5).toInt())
        }
    }

    private fun addLiveEventObserver() {
        model.sn.observe(viewLifecycleOwner, {
            binding.sn.text = "sn: $it"
        })

        model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
            }
        })
        model.battery.observe(viewLifecycleOwner, {
            binding.battery.text = "$it%"
        })
        model.heat.observe(viewLifecycleOwner, {
            binding.heat.isChecked = it
        })
        model.power.observe(viewLifecycleOwner, {
            if (it) {
                binding.power.text = "Stop massage"
            } else {
                binding.power.text = "Start massage"
            }
        })
        model.mode.observe(viewLifecycleOwner, {
            clearMode()
            when(it) {
                0 -> binding.mode1.setTextColor(resources.getColor(R.color.colorRed))
                1 -> binding.mode2.setTextColor(resources.getColor(R.color.colorRed))
                2 -> binding.mode3.setTextColor(resources.getColor(R.color.colorRed))
                3 -> binding.mode4.setTextColor(resources.getColor(R.color.colorRed))
                4 -> binding.mode5.setTextColor(resources.getColor(R.color.colorRed))
            }
        })
        model.strength.observe(viewLifecycleOwner, {
            binding.strength.value = it.toFloat()
        })
        model.duration.observe(viewLifecycleOwner, {
            binding.duration.value = (3-it)*5.0f
            binding.durationVal.text = "${(3-it)*5} min"
        })
    }

    private fun clearMode() {
        binding.mode1.setTextColor(resources.getColor(R.color.color_white))
        binding.mode2.setTextColor(resources.getColor(R.color.color_white))
        binding.mode3.setTextColor(resources.getColor(R.color.color_white))
        binding.mode4.setTextColor(resources.getColor(R.color.color_white))
        binding.mode5.setTextColor(resources.getColor(R.color.color_white))
    }

    private fun addLiveDataObserver() {
        LiveEventBus.get(EventMsgConst.EventDeviceChoosen)
                .observe(viewLifecycleOwner, {
                    connect(it as Bluetooth)
                })
    }


    private fun connect(b: Bluetooth) {
        this@P1Fragment.context?.let { bleInterface.connect(it, b.device) }
    }

    companion object {
        @JvmStatic
        fun newInstance() = P1Fragment()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
