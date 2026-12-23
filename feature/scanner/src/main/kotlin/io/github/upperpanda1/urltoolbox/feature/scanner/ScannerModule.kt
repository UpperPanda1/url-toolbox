package io.github.upperpanda1.urltoolbox.feature.scanner

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

@Module
@InstallIn(ViewModelComponent::class)
internal interface ScannerModule {
    @Binds
    fun pictureReader(reader: ContentPictureReader): PictureReader
}
