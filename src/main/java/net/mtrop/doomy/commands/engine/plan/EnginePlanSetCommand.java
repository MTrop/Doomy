/*******************************************************************************
 * Copyright (c) 2019-2025 Matt Tropiano
 * This program and the accompanying materials are made available under 
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.commands.engine.plan;

import java.util.Arrays;
import java.util.Deque;

import net.mtrop.doomy.DoomyCommand;
import net.mtrop.doomy.IOHandler;
import net.mtrop.doomy.commands.engine.EnginePlanCommand.SettingName;
import net.mtrop.doomy.managers.EngineConfigManager;
import net.mtrop.doomy.managers.EngineConfigManager.EngineSettings;
import net.mtrop.doomy.managers.EngineManager;
import net.mtrop.doomy.managers.LauncherManager.PlanType;

/**
 * A command that adds a new engine.
 * @author Matthew Tropiano
 */
public class EnginePlanSetCommand implements DoomyCommand
{
	private String name;
	private SettingName setting;
	private String newValue;

	@Override
	public void init(Deque<String> args) throws BadArgumentException
	{
		name = args.pollFirst();
		if (name == null)
			throw new BadArgumentException("Expected name of engine.");
		
		String settingName = args.pollFirst();
		if (settingName == null)
			throw new BadArgumentException("Expected name of setting.");
		
		setting = SettingName.VALUEMAP.get(settingName);
		if (setting == null)
			throw new BadArgumentException("Expected valid name of setting.");
		
		newValue = args.pollFirst();
		if (newValue == null)
			throw new BadArgumentException("Expected new value for setting.");
	}

	@Override
	public int call(IOHandler handler)
	{
		return execute(handler, name, setting, newValue);
	}

	/**
	 * Executes this command.
	 * @param handler the handler to use for I/O.
	 * @param name the engine name. 
	 * @param setting the setting type.
	 * @param newValue the new setting value.
	 * @return the return code from running the command.
	 */
	public static int execute(IOHandler handler, String name, SettingName setting, String newValue)
	{
		EngineManager mgr = EngineManager.get();
		
		if (!mgr.containsEngine(name))
		{
			handler.errln("ERROR: Engine '" + name + "' does not exist.");
			return ERROR_NOT_FOUND;
		}
		
		EngineConfigManager config = EngineConfigManager.get();
		EngineSettings settings = config.getEngineSettings(name);
		
		switch (setting)
		{
			case TYPE:
			{
				PlanType type = PlanType.VALUEMAP.get(newValue);
				if (type == null)
				{
					handler.errf("ERROR: Type '%s' is invalid. Expected one of %s.\n", newValue, Arrays.toString(PlanType.values()));
					return ERROR_BAD_ARGUMENT;
				}
				settings.plan.planTypeId = type;
			}
			break;
			
			case WORKDIR:
				settings.plan.workDir = newValue;
				break;
			case PACKAGE:
				settings.plan.packageName = newValue;
				break;
			case PACKAGECOMMANDLINE:
				settings.plan.packageCommandLine = newValue;
				break;
			case CLIENTNAME:
				settings.plan.clientName = newValue;
				break;
			case SERVERNAME:
				settings.plan.serverName = newValue;
				break;
			case SETUPNAME:
				settings.plan.setupName = newValue;
				break;
			case COMMANDLINE:
				settings.plan.commandLine = newValue;
				break;
		}

		if (!config.setEngineSettings(name, settings))
		{
			handler.errln("ERROR: Engine '" + name + "' settings were not saved.");
			return ERROR_NOT_UPDATED;
		}
		
		return ERROR_NONE;
	}

}
