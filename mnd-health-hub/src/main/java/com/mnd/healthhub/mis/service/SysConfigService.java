package com.mnd.healthhub.mis.service;

public interface SysConfigService {

    String getFlowRegulationMode(String configKey);

    boolean setConfigValue(String configAutoFlowRegulation, String string);
}
