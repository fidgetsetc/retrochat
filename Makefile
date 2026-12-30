TARGET := iphone:clang:9.3:6.0
ARCHS := armv7
include $(THEOS)/makefiles/common.mk
APPLICATION_NAME = RetroChat
RetroChat_FILES = main.m
RetroChat_CFLAGS = -fobjc-arc -Wno-deprecated-declarations -DBUILD_STAMP=$(or $(BUILD_STAMP),0)LL
RetroChat_FRAMEWORKS = UIKit CoreGraphics QuartzCore
RetroChat_LIBRARIES = sqlite3
include $(THEOS_MAKE_PATH)/application.mk
