.PHONY: project check

# Creates Shoji.xcodeproj from project.yml.
project:
	xcodegen generate --quiet

# Builds the app for the Simulator without launching it.
check: project
	xcodebuild -project Shoji.xcodeproj -scheme Shoji -configuration Debug \
		-destination 'generic/platform=iOS Simulator' -derivedDataPath build \
		-skipPackagePluginValidation ARCHS=arm64 CODE_SIGNING_ALLOWED=NO -quiet build
