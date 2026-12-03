/*******************************************************************************
 * Copyright (c) 2019-2025 Matt Tropiano
 * This program and the accompanying materials are made available under 
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.gui.swing;

import java.awt.BorderLayout;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.Action;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

import net.mtrop.doomy.DoomyCommon;
import net.mtrop.doomy.managers.EngineConfigManager;
import net.mtrop.doomy.managers.EngineConfigManager.EngineSettings;
import net.mtrop.doomy.managers.EngineManager;
import net.mtrop.doomy.managers.EngineManager.Engine;
import net.mtrop.doomy.managers.GUIManager;
import net.mtrop.doomy.managers.LanguageManager;
import net.mtrop.doomy.managers.LauncherManager.LaunchException;
import net.mtrop.doomy.managers.MessengerManager;
import net.mtrop.doomy.struct.ProcessCallable;
import net.mtrop.doomy.struct.swing.ComponentFactory.ProgressBarOrientation;
import net.mtrop.doomy.struct.swing.FormFactory.JFormField;
import net.mtrop.doomy.struct.swing.FormFactory.JFormPanel.LabelJustification;
import net.mtrop.doomy.struct.swing.FormFactory.JFormPanel.LabelSide;
import net.mtrop.doomy.struct.swing.ModalFactory.Modal;
import net.mtrop.doomy.struct.swing.TableFactory.SelectionPolicy;
import net.mtrop.doomy.struct.swing.SwingUtils;
import net.mtrop.doomy.struct.util.ObjectUtils;

import static net.mtrop.doomy.struct.swing.ContainerFactory.*;
import static net.mtrop.doomy.struct.swing.ComponentFactory.*;
import static net.mtrop.doomy.struct.swing.ModalFactory.*;
import static net.mtrop.doomy.struct.swing.FormFactory.*;
import static net.mtrop.doomy.struct.swing.LayoutFactory.*;

public class EngineTableControlPanel extends JPanel 
{
	private static final long serialVersionUID = -4932594840213904302L;

	private final MessengerManager messenger;
	private final GUIManager gui;
	private final EngineManager engineManager;
	private final EngineConfigManager engineConfigManager;
	private final LanguageManager language;
	
	private EngineTablePanel engineTable;
	private Action addAction;
	private Action renameAction;
	private Action copyAction;
	private Action editAction;
	private Action removeAction;
	private Action openFolderAction;
	private Action setupAction;

	public EngineTableControlPanel()
	{
		this.messenger = MessengerManager.get();
		this.gui = GUIManager.get();
		this.engineManager = EngineManager.get();
		this.engineConfigManager = EngineConfigManager.get();
		this.language = LanguageManager.get();
		
		this.engineTable = new EngineTablePanel(SelectionPolicy.MULTIPLE_INTERVAL, (model, event) -> onSelection(), (event) -> onOpen());

		this.addAction = actionItem(language.getText("engine.add"), (e) -> onAdd());
		this.renameAction = actionItem(language.getText("engine.rename"), (e) -> onRename());
		this.copyAction = actionItem(language.getText("engine.copy"), (e) -> onCopy());
		this.editAction = actionItem(language.getText("engine.edit"), (e) -> onEdit());
		this.removeAction = actionItem(language.getText("engine.remove"), (e) -> onRemove());
		this.openFolderAction = actionItem(language.getText("engine.open"), (e) -> onOpen());
		this.setupAction = actionItem(language.getText("engine.setup"), (e) -> onSetup());
		
		onSelection();

		this.messenger.subscribe(MessengerManager.CHANNEL_ENGINES_CHANGED, (message) -> engineTable.refreshEngines());
		
		containerOf(this, borderLayout(8, 0),
			node(BorderLayout.CENTER, engineTable),
			node(BorderLayout.EAST, containerOf(dimension(language.getInteger("engine.actions.width"), 1), borderLayout(),
				node(BorderLayout.NORTH, containerOf(gridLayout(0, 1, 0, 2),
					node(button(openFolderAction)),
					node(button(setupAction)),
					node(button(addAction)),
					node(button(renameAction)),
					node(button(copyAction)),
					node(button(editAction)),
					node(button(removeAction))
				)),
				node(BorderLayout.CENTER, containerOf())
			))
		);
	}

	private void addEngine(String name, EngineSettings settings)
	{
		if (ObjectUtils.isEmpty(name))
		{
			SwingUtils.error(this, language.getText("engine.add.error.name.blank"));
			return;
		}
	
		if (engineManager.getEngine(name) != null)
		{
			SwingUtils.error(this, language.getText("engine.add.error.name.exists"));
			return;
		}
	
		if (ObjectUtils.isEmpty(settings.fileSwitch))
		{
			SwingUtils.error(this, language.getText("engine.add.error.switch.file"));
			return;
		}
	
		if (!checkPlanPaths(settings))
			return;
		
		Long eid = engineManager.addEngine(name);
		if (eid != null)
		{
			settings.engineId = eid;
			settings.plan.engineId = eid;
			if (!engineConfigManager.setEngineSettings(name, settings))
			{
				SwingUtils.error(this, language.getText("engine.add.error.settings.save"));
				engineManager.removeEngine(name);
			}
		}
	}

	private boolean checkPlanPaths(EngineSettings settings)
	{
		switch (settings.plan.planTypeId)
		{
			default:
			case NORMAL:
			{
				if (ObjectUtils.isEmpty(settings.plan.clientName))
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.blank"));
					return false;
				}
			
				File path = new File(settings.plan.clientName);
				
				if (!path.exists())
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.noexist"));
					return false;
				}
				
				if (path.isDirectory())
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.dir"));
					return false;
				}
				
				if (ObjectUtils.isEmpty(settings.plan.workDir))
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.blank"));
					return false;
				}
			
				File workingDir = new File(settings.plan.workDir);
				
				if (!workingDir.exists())
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.noexist"));
					return false;
				}
				
				if (!workingDir.isDirectory())
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.notdir"));
					return false;
				}
				
				return true;
			}
			
			case DOSBOX:
			{
				if (ObjectUtils.isEmpty(settings.plan.packageName))
				{
					SwingUtils.error(this, language.getText("engine.add.error.dosbox.blank"));
					return false;
				}

				File dosboxpath = new File(settings.plan.packageName);
			
				if (!dosboxpath.exists())
				{
					SwingUtils.error(this, language.getText("engine.add.error.dosbox.noexist"));
					return false;
				}
				
				if (dosboxpath.isDirectory())
				{
					SwingUtils.error(this, language.getText("engine.add.error.dosbox.dir"));
					return false;
				}
				
				if (ObjectUtils.isEmpty(settings.plan.clientName))
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.blank"));
					return false;
				}
			
				File path = new File(settings.plan.clientName);
				
				if (!path.exists())
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.noexist"));
					return false;
				}
				
				if (path.isDirectory())
				{
					SwingUtils.error(this, language.getText("engine.add.error.path.dir"));
					return false;
				}
				
				if (ObjectUtils.isEmpty(settings.plan.workDir))
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.blank"));
					return false;
				}
			
				File workingDir = new File(settings.plan.workDir);
				
				if (!workingDir.exists())
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.noexist"));
					return false;
				}
				
				if (!workingDir.isDirectory())
				{
					SwingUtils.error(this, language.getText("engine.add.error.workdir.notdir"));
					return false;
				}
				
				return true;
			}

			/*
			case FLATPAK:
			{
				if (ObjectUtils.isEmpty(settings.plan.packageName))
				{
					SwingUtils.error(this, language.getText("engine.add.error.image.blank"));
					return false;
				}
				
				return true;
			}

			case APPIMAGE:
			{
				if (ObjectUtils.isEmpty(settings.plan.packageName))
				{
					SwingUtils.error(this, language.getText("engine.add.error.image.blank"));
					return false;
				}
				
				return true;
			}

			*/
		}
	}

	// Called when adding an Engine.
	private void onAdd()
	{
		final JFormField<String> engineNameField = stringField(false, true);
		EngineSettingsEditorPanel editorPanel = new EngineSettingsEditorPanel(new EngineSettings());
		
		Boolean doAdd = modal(this, language.getText("engine.add.title"), containerOf(dimension(450, 450), borderLayout(),
				node(BorderLayout.NORTH, gui.createForm(form(LabelSide.LEADING, LabelJustification.LEADING, language.getInteger("engine.settings.labelwidth")), 
					gui.formField("engine.add.form.name", engineNameField)
				)),
				node(BorderLayout.CENTER, scroll(editorPanel))
			),
			gui.createChoiceFromLanguageKey("engine.add.choice.add", (Boolean)true),
			gui.createChoiceFromLanguageKey("choice.cancel", (Boolean)false)
		).openThenDispose();
		
		if (doAdd != Boolean.TRUE)
			return;
		
		String name = engineNameField.getValue();
		EngineSettings settings = editorPanel.getSettings();
		
		addEngine(name, settings);
		
		engineTable.refreshEngines();
	}

	// Called on Engine rename.
	private void onRename()
	{
		Engine selected = engineTable.getSelectedEngines().get(0);
		
		final JFormField<String> nameField = stringField(selected.name, false, true);
		Boolean doRename = modal(this, language.getText("engine.rename.title"), containerOf(dimension(350, 32),
				node(BorderLayout.CENTER, nameField)
			),
			gui.createChoiceFromLanguageKey("engine.rename.rename", (Boolean)true),
			gui.createChoiceFromLanguageKey("choice.cancel", (Boolean)false)
		).openThenDispose();
		
		if (doRename == Boolean.TRUE)
		{
			if (ObjectUtils.isEmpty(nameField.getValue()))
			{
				SwingUtils.error(this, language.getText("engine.rename.error.blank"));
			}
			else if (engineManager.renameEngine(selected.name, nameField.getValue()))
			{
				engineTable.refreshEngines();
				messenger.publish(MessengerManager.CHANNEL_PRESETS_CHANGED, true);
			}
		}
	}

	// Called when copying an engine.
	private void onCopy()
	{
		Engine source = engineTable.getSelectedEngines().get(0);
		EngineSettings settings = engineConfigManager.getEngineSettings(source.name);
		
		final JFormField<String> engineNameField = stringField(false, true);
		EngineSettingsEditorPanel editorPanel = new EngineSettingsEditorPanel(new EngineSettings(settings));
		
		Boolean doCopy = modal(this, language.getText("engine.copy.title"), containerOf(dimension(450, 450), borderLayout(),
				node(BorderLayout.NORTH, gui.createForm(form(LabelSide.LEADING, LabelJustification.LEADING, language.getInteger("engine.settings.labelwidth")), 
					gui.formField("engine.copy.form.name", engineNameField)
				)),
				node(BorderLayout.CENTER, scroll(editorPanel))
			),
			gui.createChoiceFromLanguageKey("engine.copy.choice.add", (Boolean)true),
			gui.createChoiceFromLanguageKey("choice.cancel", (Boolean)false)
		).openThenDispose();
		
		if (doCopy != Boolean.TRUE)
			return;
		
		String name = engineNameField.getValue();
		settings = editorPanel.getSettings();
		
		addEngine(name, settings);
		
		engineTable.refreshEngines();
	}
	
	// Called when editing an engine.
	private void onEdit()
	{
		Engine source = engineTable.getSelectedEngines().get(0);
		EngineSettings settings = engineConfigManager.getEngineSettings(source.name);
		
		EngineSettingsEditorPanel editorPanel = new EngineSettingsEditorPanel(new EngineSettings(settings));
		
		Boolean doSave = modal(this, language.getText("engine.edit.title"), containerOf(dimension(450, 450), borderLayout(),
				node(BorderLayout.CENTER, scroll(editorPanel))
			),
			gui.createChoiceFromLanguageKey("engine.edit.choice.save", (Boolean)true),
			gui.createChoiceFromLanguageKey("choice.cancel", (Boolean)false)
		).openThenDispose();
		
		if (doSave != Boolean.TRUE)
			return;
		
		String name = source.name;
		settings = editorPanel.getSettings();
		
		if (!engineConfigManager.setEngineSettings(name, settings))
		{
			SwingUtils.error(this, language.getText("engine.edit.error.settings.save"));
		}
		
		engineTable.refreshEngines();
	}
	
	// Called when removing engines.
	private void onRemove()
	{
		final List<Engine> selected = engineTable.getSelectedEngines();
		if (SwingUtils.noTo(this, language.getText("engine.remove.message", selected.size())))
			return;

		final JProgressBar progressBar = progressBar(ProgressBarOrientation.HORIZONTAL);
		final JLabel progressLabel = label("0%");
	
		final Modal<Boolean> cancelProgressModal = modal(this, language.getText("engine.remove.title"), 
			containerOf(dimension(350, 24), borderLayout(8, 0),
				node(BorderLayout.CENTER, progressBar),
				node(BorderLayout.LINE_END, progressLabel)
			),
			gui.createChoiceFromLanguageKey("choice.cancel", (Boolean)true)
		);
			
		SwingUtils.invoke(() -> {
			progressBar.setMinimum(0);
			progressBar.setIndeterminate(true);
			progressBar.setMaximum(selected.size());
		});

		final AtomicBoolean cancelSwitch = new AtomicBoolean(false);

		gui.taskModal(cancelProgressModal, cancelSwitch, () -> 
		{
			int c = 0;
			for (Engine engine : selected)
			{
				if (cancelSwitch.get())
					return;
	
				final int count = c;
				SwingUtils.invoke(() -> {
					progressBar.setValue(count);
					progressBar.setIndeterminate(false);
					progressLabel.setText((int)((float)count / selected.size() * 100) + "%");
				});
				
				engineManager.removeEngine(engine.name);
				c++;
			}
		});
		
		engineTable.refreshEngines();
		messenger.publish(MessengerManager.CHANNEL_PRESETS_CHANGED, true);
	}
	
	// Called when opening an engine's folder.
	private void onOpen()
	{
		List<Engine> selectedEngines = engineTable.getSelectedEngines();
		if (selectedEngines.isEmpty())
			return;
		
		Engine source = selectedEngines.get(0);
		EngineSettings settings = engineConfigManager.getEngineSettings(source.name);
		DoomyCommon.openInSystemBrowser(new File(settings.plan.clientName));
	}
	
	// Called when opening an engine's folder.
	private void onSetup()
	{
		List<Engine> selectedEngines = engineTable.getSelectedEngines();
		if (selectedEngines.isEmpty())
			return;
		
		Engine source = selectedEngines.get(0);
		EngineSettings settings = engineConfigManager.getEngineSettings(source.name);
		
		try {
			ProcessCallable proc = settings.plan.planTypeId.createSetupProcess(settings.plan);
			proc.exec();
		} catch (LaunchException e) {
			SwingUtils.error(this, e.getLocalizedMessage());
		} catch (IOException e) {
			SwingUtils.error(this, language.getText("engine.setup.ioerror", settings.plan.setupName));
		}
	}
	
	private void onSelection()
	{
		List<Engine> engines = engineTable.getSelectedEngines();
		removeAction.setEnabled(!engines.isEmpty());
		copyAction.setEnabled(engines.size() == 1);
		editAction.setEnabled(engines.size() == 1);
		openFolderAction.setEnabled(engines.size() == 1);
		renameAction.setEnabled(engines.size() == 1);
	}
	
}
