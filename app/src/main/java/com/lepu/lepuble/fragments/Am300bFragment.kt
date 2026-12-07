package com.lepu.lepuble.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.CompoundButton
import android.widget.Toast
import androidx.annotation.FloatRange
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.MutableLiveData
import com.afollestad.materialdialogs.MaterialDialog
import com.bigkoo.pickerview.builder.OptionsPickerBuilder
import com.blankj.utilcode.util.LogUtils
import com.jeremyliao.liveeventbus.LiveEventBus
import com.lepu.lepuble.R
import com.lepu.lepuble.databinding.FragmentAm300bBinding
import com.lepu.lepuble.ble.Am300bBleInterface
import com.lepu.lepuble.ble.cmd.Am300Obj
import com.lepu.lepuble.ble.cmd.AmResponse
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.utils.HexString
import com.lepu.lepuble.vals.EventMsgConst
import com.lepu.lepuble.viewmodel.Am300bViewModel
import com.lepu.lepuble.viewmodel.MainViewModel
import java.util.*
import kotlin.concurrent.schedule

class Am300bFragment : Fragment() {

    private var _binding: FragmentAm300bBinding? = null
    private val binding get() = checkNotNull(_binding)

    private lateinit var bleInterface: Am300bBleInterface

    private val model: Am300bViewModel by viewModels()
    private val activityModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bleInterface = Am300bBleInterface()
        bleInterface.setViewModel(model)

        initParams()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        _binding = FragmentAm300bBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addLiveDataObserver()
        addLiveEventObserver()
        initView()
    }

    private fun initView() {
        binding.setSn.setOnClickListener {
            val sn = binding.etSn.text.toString()
            if (sn.length != 4) {
                Toast.makeText(activity, "Enter a valid serial number.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            LogUtils.d("set sn: $sn")
            bleInterface.setSn(sn)
        }

        binding.emgStart.setOnClickListener {
            bleInterface.startEmg()
        }
        binding.emgEnd.setOnClickListener {
            bleInterface.endEmg()
        }

        binding.checkAb.setOnCheckedChangeListener { buttonView, isChecked ->
            model.is_ab.value = isChecked

            if (isChecked) {
                model.frequency_b.value = model.frequency_a.value
                model.bandwidth_b.value = model.bandwidth_a.value
                model.raise_b.value = model.raise_a.value
                model.fall_b.value = model.fall_a.value
                model.duration_b.value = model.duration_a.value
                model.rest_b.value = model.rest_a.value

                updateParams(3)
            }

        }

        binding.spAFreq.setOnClickListener {
            val list = (1 .. 120).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.frequency_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.frequency_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }
        binding.spBFreq.setOnClickListener {
            val list = (1 .. 120).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.frequency_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.frequency_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }

        binding.spABandwidth.setOnClickListener {
            val list = (50 .. 450).step(50).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.bandwidth_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.bandwidth_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }
        binding.spBBandwidth.setOnClickListener {
            val list = (50 .. 450).step(50).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.bandwidth_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.bandwidth_a.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }

        binding.spARaise.setOnClickListener {
            val list = mutableListOf<Float>()
            for (i in 0 .. 180) {
                list.add(i/10.0f)
            }
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.raise_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.raise_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Float>()

            picker.setPicker(list)
            picker.show()
        }
        binding.spBRaise.setOnClickListener {
            val list = mutableListOf<Float>()
            for (i in 0 .. 180) {
                list.add(i/10.0f)
            }
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.raise_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.raise_a.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Float>()

            picker.setPicker(list)
            picker.show()
        }

        binding.spAFall.setOnClickListener {
            val list = mutableListOf<Float>()
            for (i in 0 .. 180) {
                list.add(i/10.0f)
            }
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.fall_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.fall_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Float>()

            picker.setPicker(list)
            picker.show()
        }
        binding.spBFall.setOnClickListener {
            val list = mutableListOf<Float>()
            for (i in 0 .. 180) {
                list.add(i/10.0f)
            }
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.fall_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.fall_a.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Float>()

            picker.setPicker(list)
            picker.show()
        }

        binding.spADuration.setOnClickListener {
            val list = (0 .. 60).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.duration_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.duration_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }
        binding.spBDuration.setOnClickListener {
            val list = (0 .. 60).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.duration_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.duration_a.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }

        binding.spAReset.setOnClickListener {
            val list = (0 .. 60).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.rest_a.value = list[options1]
                if (model.is_ab.value!!) {
                    model.rest_b.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(1)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }
        binding.spBReset.setOnClickListener {
            val list = (0 .. 60).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.rest_b.value = list[options1]
                if (model.is_ab.value!!) {
                    model.rest_a.value = list[options1]
                    updateParams(3)
                } else {
                    updateParams(2)
                }
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }

        binding.spIntensityA.setOnClickListener {
            val list = (0 .. 90).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.channelA.value = list[options1]
                updateIntensity(model.channelA.value!!, 1)
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }
        binding.spIntensityB.setOnClickListener {
            val list = (0 .. 90).toMutableList()
            val picker = OptionsPickerBuilder(this.activity) {options1, options2, options3, v ->
                model.channelB.value = list[options1]
                updateIntensity(model.channelB.value!!, 2)
            }.build<Int>()
            picker.setPicker(list)
            picker.show()
        }

        binding.intensityStartA.setOnClickListener {
//            if (model.is_ab.value!!) {
//                bleInterface.startIntensity(3)
//            } else {
                bleInterface.startIntensity(1)
//            }
        }
        binding.intensityStartB.setOnClickListener {
//            if (model.is_ab.value!!) {
//                bleInterface.startIntensity(3)
//            } else {
                bleInterface.startIntensity(2)
//            }
        }

        binding.intensityStartAb.setOnClickListener {
            bleInterface.startIntensity(3)
        }

        binding.intensityEnd.setOnClickListener {
            bleInterface.endIntensity(model.channel.value!!)
        }

        binding.btn1.setOnClickListener {
            bleInterface.queryParam()
        }
        binding.btn2.setOnClickListener {
            bleInterface.queryIntensity()
        }
        binding.btn3.setOnClickListener {
            bleInterface.queryWorkingStatus()
        }
        
        binding.etAHwGain.setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val g = binding.etAHwGain.text.toString().toInt()
                bleInterface.setHwGain(g, 1)
                LogUtils.d("set HW Gain: $g, channel A")
            }
            false
        }

        binding.etBHwGain.setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val g = binding.etBHwGain.text.toString().toInt()
                bleInterface.setHwGain(g, 2)
                LogUtils.d("set HW Gain: $g, channel B")
            }
            false
        }
    }

    private fun updateIntensity(value: Int, channel: Int) {
        bleInterface.setIntensity(value, channel)
    }

    private fun updateParams(channel: Int) {

        when(channel) {
            2->bleInterface.setParam(
                channel,
                model.frequency_b.value!!,
                model.bandwidth_b.value!!,
                model.raise_b.value!!,
                model.fall_b.value!!,
                model.duration_b.value!!,
                model.rest_b.value!!
            )
            else->bleInterface.setParam(
                channel,
                model.frequency_a.value!!,
                model.bandwidth_a.value!!,
                model.raise_a.value!!,
                model.fall_a.value!!,
                model.duration_a.value!!,
                model.rest_a.value!!
            )
        }

        model.channelA.value = 0
        model.channelB.value = 0
    }

    private fun initParams() {
        model.is_ab.value = false
        model.channel.value = 3
        model.frequency_a.value = 100
        model.frequency_b.value = 100
        model.bandwidth_a.value = 200
        model.bandwidth_b.value = 200
        model.raise_a.value = 1.0f
        model.raise_b.value = 1.0f
        model.fall_a.value = 1.0f
        model.fall_b.value = 1.0f
        model.duration_a.value = 5
        model.duration_b.value = 5
        model.rest_a.value = 5
        model.rest_b.value = 5
        model.channelA.value = 0
        model.channelB.value = 0

        /**
         * test
         */
//        model.emgLead.value = Am300Obj.EmgLeadState(byteArrayOf(0x00, 0x01))
//        Timer().schedule(1000) {model.emgLead.postValue(Am300Obj.EmgLeadState(byteArrayOf(0x02, 0x00)))}
//        Timer().schedule(3000) {model.emgLead.postValue(Am300Obj.EmgLeadState(byteArrayOf(0x03, 0x01)))}
    }

    private fun addLiveDataObserver() {
        model.sn.observe(viewLifecycleOwner, {
            if (it == null) {
                binding.deviceSn.text = "no bind device"
            } else {
                binding.deviceSn.text = it
            }
        })
        model.version.observe(viewLifecycleOwner, {
            binding.version.text = it
        })
        model.battery.observe(viewLifecycleOwner, {
            binding.battery.setImageLevel(it)
            binding.batteryLevel.text = "${it}%"
        })

        model.connect.observe(viewLifecycleOwner, {
            if (it) {
                binding.bleState.setImageResource(R.mipmap.bluetooth_ok)
                binding.battery.visibility = View.VISIBLE
            } else {
                binding.bleState.setImageResource(R.mipmap.bluetooth_error)
                binding.battery.visibility = View.INVISIBLE
            }
        })

        model.emgState.observe(viewLifecycleOwner, {
            if (it) {
                Toast.makeText(context, "EMG streaming started.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "EMG streaming stopped.", Toast.LENGTH_SHORT).show()
            }
        })

        model.emgPkg.observe(viewLifecycleOwner, {
            binding.channelA.text = "A: ${it.a}"
            binding.channelB.text = "B: ${it.b}"
        })
//
        model.emgLead.observe(viewLifecycleOwner, {
//            if (it.electrode_lead) {
//                electrode_lead.visibility = View.INVISIBLE
//            } else {
//                electrode_lead.visibility = View.VISIBLE
//            }
//
//            if (it.probe_lead) {
//                probe_lead.visibility = View.INVISIBLE
//            } else {
//                probe_lead.visibility = View.VISIBLE
//            }

            binding.electrodeLead.text = if (it.electrode1) {
                ""
            } else {
                "Electrode 1 detached"
            }

            var probe = ""
            if (!it.probeA) {
                probe += "Channel A detached"
            }
            if (!it.probeB) {
                probe += "Channel B detached"
            }
            binding.probeLead.text = probe
        })

//        model.channel.observe(viewLifecycleOwner, {
//            val list = listOf<String>("A 通道", "B 通道", "A+B 通道")
//            sp_channel.text = list[it-1]
//        })

        model.frequency_a.observe(viewLifecycleOwner, {
            binding.spAFreq.text = "$it Hz"
        })
        model.bandwidth_a.observe(viewLifecycleOwner, {
            binding.spABandwidth.text = "$it us"
        })
        model.raise_a.observe(viewLifecycleOwner, {
            binding.spARaise.text = "$it s"
        })
        model.fall_a.observe(viewLifecycleOwner, {
            binding.spAFall.text = "$it s"
        })
        model.duration_a.observe(viewLifecycleOwner, {
            binding.spADuration.text = "$it s"
        })
        model.rest_a.observe(viewLifecycleOwner, {
            binding.spAReset.text = "$it s"
        })

        model.frequency_b.observe(viewLifecycleOwner, {
            binding.spBFreq.text = "$it Hz"
        })
        model.bandwidth_b.observe(viewLifecycleOwner, {
            binding.spBBandwidth.text = "$it us"
        })
        model.raise_b.observe(viewLifecycleOwner, {
            binding.spBRaise.text = "$it s"
        })
        model.fall_b.observe(viewLifecycleOwner, {
            binding.spBFall.text = "$it s"
        })
        model.duration_b.observe(viewLifecycleOwner, {
            binding.spBDuration.text = "$it s"
        })
        model.rest_b.observe(viewLifecycleOwner, {
            binding.spBReset.text = "$it s"
        })
        model.channelA.observe(viewLifecycleOwner, {
            binding.spIntensityA.text = "$it mA"
        })
        model.channelB.observe(viewLifecycleOwner, {
            binding.spIntensityB.text = "$it mA"
        })
    }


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
        this@Am300bFragment.context?.let { bleInterface.connect(it, b.device) }
    }

    companion object {
        @JvmStatic
        fun newInstance() = Am300bFragment()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
