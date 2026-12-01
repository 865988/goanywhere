package com.wei.goanywhere.joystick

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.wei.goanywhere.R
import com.wei.goanywhere.databinding.JoystickButtonBinding

class ButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    fun interface Listener {
        fun onDirectionChanged(auto: Boolean, angleDegrees: Double, radiusRatio: Double)
    }

    private val binding = JoystickButtonBinding.inflate(LayoutInflater.from(context), this, true)
    private val accentColor = ContextCompat.getColor(context, R.color.colorAccent)
    private val normalColor = ContextCompat.getColor(context, R.color.black)

    private var listener: Listener? = null
    private var isAutoLocked = true
    private var activeDirectionButton: ImageButton? = null

    private val directionButtons: List<Pair<ImageButton, Double>> = listOf(
        binding.btnEast to 0.0,
        binding.btnNorthEast to 45.0,
        binding.btnNorth to 90.0,
        binding.btnNorthWest to 135.0,
        binding.btnWest to 180.0,
        binding.btnSouthWest to 225.0,
        binding.btnSouth to 270.0,
        binding.btnSouthEast to 315.0
    )

    init {
        binding.btnCenter.setColorFilter(accentColor)
        binding.btnCenter.setOnClickListener {
            isAutoLocked = !isAutoLocked
            if (isAutoLocked) {
                binding.btnCenter.setImageResource(R.drawable.ic_lock_close)
                binding.btnCenter.setColorFilter(accentColor)
            } else {
                binding.btnCenter.setImageResource(R.drawable.ic_lock_open)
                binding.btnCenter.setColorFilter(normalColor)
                clearActiveDirection()
                listener?.onDirectionChanged(false, 0.0, 0.0)
            }
        }

        directionButtons.forEach { (button, angle) ->
            button.setOnClickListener {
                if (isAutoLocked) {
                    if (activeDirectionButton == button) {
                        clearActiveDirection()
                        listener?.onDirectionChanged(false, angle, 0.0)
                    } else {
                        clearActiveDirection()
                        activeDirectionButton = button
                        button.setColorFilter(accentColor)
                        listener?.onDirectionChanged(true, angle, 1.0)
                    }
                } else {
                    listener?.onDirectionChanged(false, angle, 1.0)
                }
            }
        }
    }

    private fun clearActiveDirection() {
        activeDirectionButton?.setColorFilter(normalColor)
        activeDirectionButton = null
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }
}
