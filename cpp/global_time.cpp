// global_time.cpp
#include "global_time.h"

std::chrono::high_resolution_clock::time_point g_globalStartTime = std::chrono::high_resolution_clock::now();