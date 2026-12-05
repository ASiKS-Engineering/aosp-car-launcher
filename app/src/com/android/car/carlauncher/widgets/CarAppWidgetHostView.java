/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.car.carlauncher.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.widget.remotecompose.CarRemoteComposeApplier;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.util.Log;
import android.util.SizeF;
import android.view.ContextThemeWrapper;
import android.view.Display;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.RemoteViews;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.car.carlauncher.R;
import com.android.car.oem.tokens.Token;

import java.util.List;

/**
 * Custom {@link AppWidgetHostView} used in the car launcher to display app widgets.
 * It handles custom sizing and context creation for widget inflation,
 * particularly for widgets containing remote compose documents.
 */
public class CarAppWidgetHostView extends BaseLauncherAppWidgetHostView {
    private static final String TAG = "CarAppWidgetHostView";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    // Flag to suppress default padding applied by the AppWidgetHostView.
    // This is necessary to prevent the system's default widget padding from overriding
    // our custom layout margins and ensuring precise control over the widget's appearance.
    private boolean mDisableSetPadding = false;
    private RemoteViews mLastRemoteViews;
    private int mWidth;
    private int mHeight;
    private int mScaledWidth;
    private int mScaledHeight;
    private Context mThemedWindowContext;
    private final LongPressDetector mLongPressDetector;

    public CarAppWidgetHostView(Context context) {
        this(context, null);
    }

    @VisibleForTesting
    CarAppWidgetHostView(Context context, @Nullable LongPressDetector detector) {
        super(context);
        mLongPressDetector = detector != null ? detector : new LongPressDetector(this);
        float scaleFactor = getResources().getFloat(R.dimen.widget_scale_factor);
        setScaleX(scaleFactor);
        setScaleY(scaleFactor);
        setFocusable(true);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        mLongPressDetector.onTouchEvent(ev);
        return mLongPressDetector.hasPerformedLongPress() || super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        mLongPressDetector.onTouchEvent(ev);
        boolean handled = super.onTouchEvent(ev);
        if (!handled && ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            cancelLongPress();
        }
        return handled;
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        if (disallowIntercept) {
            cancelLongPress();
        }
        super.requestDisallowInterceptTouchEvent(disallowIntercept);
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();
        if (mLongPressDetector != null) {
            mLongPressDetector.cancelLongPress();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelLongPress();
    }

    /**
     * Binds the widget with its provider information and sets its initial size using container
     * dimensions.
     *
     * @param containerWidth  The measured width of the container, or <= 0 for default.
     * @param containerHeight The measured height of the container, or <= 0 for default.
     * @param customWidth     The custom width requested by the user, or <= 0 for default.
     * @param customHeight    The custom height requested by the user, or <= 0 for default.
     */
    public void bind(int containerWidth, int containerHeight, int customWidth, int customHeight) {
        if (DEBUG) {
            Log.d(TAG, "bind: containerWidth=" + containerWidth
                    + ", containerHeight=" + containerHeight
                    + ", customWidth=" + customWidth
                    + ", customHeight=" + customHeight);
        }
        AppWidgetProviderInfo info = getAppWidgetInfo();
        if (info == null) {
            Log.w(TAG, "Widget info not found");
            return;
        }

        float scaleFactor = getResources().getFloat(R.dimen.widget_scale_factor);
        setScaleX(scaleFactor);
        setScaleY(scaleFactor);

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(getContext(), info,
                        containerWidth, containerHeight, customWidth, customHeight);

        if (mWidth == dims.width && mHeight == dims.height
                && mScaledWidth == dims.scaledWidth && mScaledHeight == dims.scaledHeight) {
            if (DEBUG) {
                Log.d(TAG, "bind: dimensions unchanged (" + mWidth + "x" + mHeight + "), skipping");
            }
            return;
        }

        mWidth = dims.width;
        mHeight = dims.height;
        mScaledWidth = dims.scaledWidth;
        mScaledHeight = dims.scaledHeight;
        if (DEBUG) {
            Log.d(TAG, "bind: calculated dims " + mWidth + "x" + mHeight
                    + ", scaled " + mScaledWidth + "x" + mScaledHeight);
        }

        if (DEBUG) {
            Log.d(TAG, String.format(
                    "Widget dimensions for %s is: (%d, %d) and scaled dimensions: (%d, %d)",
                    info.provider, mWidth, mHeight, mScaledWidth, mScaledHeight));
        }

        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) {
            lp.width = mScaledWidth;
            lp.height = mScaledHeight;
            setLayoutParams(lp);
        }

        Bundle options = new Bundle();
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, mScaledWidth);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, mScaledWidth);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, mScaledHeight);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, mScaledHeight);

        updateAppWidgetSize(options, List.of(new SizeF(mScaledWidth, mScaledHeight)));
    }

    @Override
    public void setAppWidget(int appWidgetId, AppWidgetProviderInfo info) {
        mDisableSetPadding = true;
        super.setAppWidget(appWidgetId, info);
        mDisableSetPadding = false;
    }

    @Override
    public void setPadding(int left, int top, int right, int bottom) {
        if (!mDisableSetPadding) {
            super.setPadding(left, top, right, bottom);
        }
    }

    @Override
    public void updateAppWidget(RemoteViews remoteViews) {
        mLastRemoteViews = remoteViews;
        if (DEBUG) {
            ComponentName provider = getAppWidgetInfo() != null ? getAppWidgetInfo().provider
                    : null;
            Log.d(TAG, "updateAppWidget: provider=" + provider);
        }
        if (remoteViews != null) {
            Context contextToUse = prepareContext(getContext());
            AppWidgetProviderInfo info = getAppWidgetInfo();
            if (info != null) {
                contextToUse = CarRemoteComposeApplier.createContext(contextToUse,
                        info.provider.getPackageName());
            }
            View view = remoteViews.apply(contextToUse, this);

            removeAllViews();
            prepareView(view);

            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp == null) {
                lp = new LayoutParams(mScaledWidth, mScaledHeight);
            } else {
                lp.width = mScaledWidth;
                lp.height = mScaledHeight;
            }
            if (lp instanceof LayoutParams) {
                ((LayoutParams) lp).gravity = Gravity.CENTER;
            }
            setLayoutParams(lp);

            addView(view);
        } else {
            super.updateAppWidget(remoteViews);
        }
    }

    private Context prepareContext(Context baseContext) {
        Context oemContext = Token.createOemStyledContext(baseContext);
        if (mThemedWindowContext == null) {
            Activity activity = findActivity(baseContext);
            int windowType = WindowManager.LayoutParams.TYPE_APPLICATION;
            if (activity != null) {
                windowType = activity.getWindow().getAttributes().type;
            }
            Display display;
            if (activity != null) {
                display = activity.getDisplay();
            } else {
                DisplayManager dm = baseContext.getSystemService(DisplayManager.class);
                display = dm.getDisplay(Display.DEFAULT_DISPLAY);
            }
            Context windowContext = baseContext.createDisplayContext(display)
                    .createWindowContext(windowType, null);
            mThemedWindowContext = new ContextThemeWrapper(
                    windowContext, R.style.Theme_Launcher);
        }
        return new ContextWrapper(oemContext) {
            private LayoutInflater mInflater;

            @Override
            public Context getBaseContext() {
                return mThemedWindowContext;
            }

            @Override
            public Object getSystemService(String name) {
                if (LAYOUT_INFLATER_SERVICE.equals(name)) {
                    if (mInflater == null) {
                        LayoutInflater cleanInflater = mThemedWindowContext
                                .getSystemService(LayoutInflater.class);
                        mInflater = cleanInflater.cloneInContext(this);
                    }
                    return mInflater;
                }
                return super.getSystemService(name);
            }
        };
    }

    /**
     * Re-inflates the widget's RemoteViews to reflect configuration or theme changes
     * while preserving calculated layout dimensions and reusing the existing window context.
     */
    public void reinflateRemoteViews() {
        if (mLastRemoteViews != null) {
            updateAppWidget(mLastRemoteViews);
        }
    }

    /**
     * Returns the unscaled height of the widget in pixels.
     */
    public int getWidgetHeight() {
        return mHeight;
    }

    /**
     * Returns the unscaled width of the widget in pixels.
     */
    public int getWidgetWidth() {
        return mWidth;
    }



    private static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}
