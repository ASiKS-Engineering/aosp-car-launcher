/*
 * Copyright (C) 2023 The Android Open Source Project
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

package com.android.car.carlauncher.telecom;

import com.android.car.telephony.calling.InCallServiceManager;

/**
 * Provides an instance of {@link InCallServiceManager} which manages the InCallServiceImpl.
 *
 * @deprecated This class is only kept to support the legacy control bar during the transition
 * to the Flexible Control Bar. Once the flexible_control_bar flag is fully rolled out and the
 * legacy control bar is removed, this class should be deleted.
 *
 * TODO(b/535671012): This provider and its dependency on car-telephony-common are preserved
 * solely for the legacy control bar. Remove this once the legacy control bar is fully deprecated.
 */
@Deprecated
public class InCallServiceManagerProvider {
    private static final InCallServiceManager sInstance = new InCallServiceManager();

    private InCallServiceManagerProvider() {}

    /**
     * Creates a singleton instance of {@link InCallServiceManager}  .
     */
    public static InCallServiceManager get() {
        return sInstance;
    }
}
