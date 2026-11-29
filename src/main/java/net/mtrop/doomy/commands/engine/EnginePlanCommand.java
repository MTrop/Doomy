/*******************************************************************************
 * Copyright (c) 2019-2025 Matt Tropiano
 * This program and the accompanying materials are made available under 
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.commands.engine;

import java.util.Deque;
import java.util.Map;

import net.mtrop.doomy.DoomyCommand;
import net.mtrop.doomy.IOHandler;
import net.mtrop.doomy.managers.EngineConfigManager;
import net.mtrop.doomy.managers.EngineConfigManager.EngineSettings;
import net.mtrop.doomy.managers.EngineManager;
import net.mtrop.doomy.struct.util.EnumUtils;
import net.mtrop.doomy.struct.util.ObjectUtils;

/**
 * A command that adds a new engine.
 * @author Matthew Tropiano
 */
public class EnginePlanCommand implements DoomyCommand
{
	public enum SettingName
	{
		TYPE,
		WORKDIR,
		PACKAGE,
		PACKAGECOMMANDLINE,
		CLIENTNAME,
		SETUPNAME,
		SERVERNAME,
		COMMANDLINE,
		;
		
		public static final Map<String, SettingName> VALUEMAP = EnumUtils.createCaseInsensitiveNameMap(SettingName.class);
		
	}
	
	private String name;

	@Override
	public void init(Deque<String> args) throws BadArgumentException
	{
		name = args.pollFirst();
		if (name == null)
			throw new BadArgumentException("Expected name of engine.");
	}

	@Override
	public int call(IOHandler handler)
	{
		return execute(handler, name);
	}

	/**
	 * Executes this command.
	 * @param handler the handler to use for I/O.
	 * @param name the engine name. 
	 * @return the return code from running the command.
	 */
	public static int execute(IOHandler handler, String name)
	{
		EngineManager mgr = EngineManager.get();
		
		if (!mgr.containsEngine(name))
		{
			handler.errln("ERROR: Engine '" + name + "' does not exist.");
			return ERROR_NOT_FOUND;
		}
		
		EngineSettings settings = EngineConfigManager.get().getEngineSettings(name);
		
		handler.outln("Name               Value");
		handler.outln("====               =====");
		handler.outln("type               " + settings.plan.planTypeId.name());
		handler.outln("workdir            " + (ObjectUtils.isEmpty(settings.plan.workDir) ? "" : settings.plan.workDir));
		handler.outln("package            " + (ObjectUtils.isEmpty(settings.plan.packageName) ? "" : settings.plan.packageName));
		handler.outln("packageCommandLine " + (ObjectUtils.isEmpty(settings.plan.packageCommandLine) ? "" : settings.plan.packageCommandLine));
		handler.outln("clientName         " + (ObjectUtils.isEmpty(settings.plan.clientName) ? "" : settings.plan.clientName));
		handler.outln("setupName          " + (ObjectUtils.isEmpty(settings.plan.setupName) ? "" : settings.plan.setupName));
		handler.outln("serverName         " + (ObjectUtils.isEmpty(settings.plan.serverName) ? "" : settings.plan.serverName));
		handler.outln("commandLine        " + (ObjectUtils.isEmpty(settings.plan.commandLine) ? "" : settings.plan.commandLine));
		
		return ERROR_NONE;
	}

}
