/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.car.carlauncher.widgets.host;

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;
import static com.android.dx.mockito.inline.extended.ExtendedMockito.mockitoSession;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.content.ComponentName;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockitoSession;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class WidgetHostViewModelTest {

    @Rule
    public final InstantTaskExecutorRule mInstantTaskExecutorRule = new InstantTaskExecutorRule();

    private static final List<WidgetConfiguration> FAKE_WIDGETS = List.of(
            new WidgetConfiguration("1", new ComponentName("pkg", "cls1"), 101, -1, -1)
    );

    private Application mApplication;
    private WidgetHostViewModel mViewModel;
    private WidgetRepository mMockRepository;
    private MutableLiveData<List<WidgetConfiguration>> mMockWidgetsLiveData;
    private MockitoSession mMockitoSession;

    @Before
    public void setUp() throws Exception {
        mMockitoSession = mockitoSession()
                .initMocks(this)
                .mockStatic(WidgetRepository.class)
                .strictness(Strictness.LENIENT)
                .startMocking();

        mApplication = ApplicationProvider.getApplicationContext();
        mMockRepository = mock(WidgetRepository.class);
        mMockWidgetsLiveData = new MutableLiveData<>(FAKE_WIDGETS);
        when(mMockRepository.getWidgetsLiveData()).thenReturn(mMockWidgetsLiveData);
        when(mMockRepository.getWidgets()).thenAnswer(
                invocation -> mMockWidgetsLiveData.getValue());

        doReturn(mMockRepository)
                .when(() -> WidgetRepository.getInstance(any()));

        mViewModel = new WidgetHostViewModel(mApplication);
    }

    @After
    public void tearDown() {
        if (mMockitoSession != null) {
            mMockitoSession.finishMocking();
        }
    }

    @Test
    public void testActiveWidgets_doesNotEmitInitially() {
        List<WidgetConfiguration> emitted = new ArrayList<>();
        mViewModel.getActiveWidgets().observeForever(widgets -> {
            emitted.addAll(widgets);
        });

        assertThat(emitted).isEmpty();
    }

    @Test
    public void testActiveWidgets_doesNotEmitWhenOnlyUserUnlocked() {
        List<WidgetConfiguration> emitted = new ArrayList<>();
        mViewModel.getActiveWidgets().observeForever(widgets -> {
            emitted.addAll(widgets);
        });

        mViewModel.setUserUnlocked(true);

        assertThat(emitted).isEmpty();
    }

    @Test
    public void testActiveWidgets_doesNotEmitWhenOnlyLayoutComplete() {
        mViewModel.setUserUnlocked(false);
        List<WidgetConfiguration> emitted = new ArrayList<>();
        mViewModel.getActiveWidgets().observeForever(widgets -> {
            emitted.addAll(widgets);
        });

        mViewModel.setLayoutComplete(true);

        assertThat(emitted).isEmpty();
    }

    @Test
    public void testActiveWidgets_emitsWhenBothConditionsMet() {
        final List<WidgetConfiguration>[] emitted = new List[1];
        mViewModel.getActiveWidgets().observeForever(widgets -> {
            emitted[0] = widgets;
        });

        mViewModel.setUserUnlocked(true);
        mViewModel.setLayoutComplete(true);

        assertThat(emitted[0]).isEqualTo(FAKE_WIDGETS);
    }

    @Test
    public void testActiveWidgets_emitsUpdatesAfterConditionsMet() {
        mViewModel.setUserUnlocked(true);
        mViewModel.setLayoutComplete(true);
        List<WidgetConfiguration> initial = getValue(mViewModel.getActiveWidgets());
        assertThat(initial).isEqualTo(FAKE_WIDGETS);
        List<WidgetConfiguration> updatedList = List.of();

        mMockWidgetsLiveData.setValue(updatedList);

        List<WidgetConfiguration> newList = getValue(mViewModel.getActiveWidgets());
        assertThat(newList).isEqualTo(updatedList);
    }

    @SuppressWarnings("unchecked")
    private <T> T getValue(LiveData<T> liveData) {
        final Object[] data = new Object[1];
        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T t) {
                data[0] = t;
                liveData.removeObserver(this);
            }
        };
        liveData.observeForever(observer);
        return (T) data[0];
    }
}
