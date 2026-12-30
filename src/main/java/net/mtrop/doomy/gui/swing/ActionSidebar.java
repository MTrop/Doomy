/*******************************************************************************
 * Copyright (c) 2019-2026 Matt Tropiano
 * This program and the accompanying materials are made available under
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.gui.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JSplitPane;

import static net.mtrop.doomy.struct.swing.ContainerFactory.*;
import static net.mtrop.doomy.struct.swing.LayoutFactory.*;

/**
 * A resizable right-hand column of actions, sized to the current button fonts.
 */
final class ActionSidebar
{
	private ActionSidebar() {}

	static JSplitPane create(Component content, int defaultWidth, Node ... actions)
	{
		JPanel sidebar = new JPanel(new BorderLayout())
		{
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize()
			{
				Dimension preferred = super.getPreferredSize();
				return new Dimension(Math.max(defaultWidth, preferred.width), preferred.height);
			}
		};

		sidebar.add(containerOf(gridLayout(0, 1, 0, 2), actions), BorderLayout.NORTH);
		setActionTooltips(sidebar);

		JSplitPane pane = split(content, sidebar);
		pane.setBorder(null);
		// When the window is resized, give the available space to the table.
		// The user can still drag the divider to change the action column width.
		pane.setResizeWeight(1.0);
		return pane;
	}

	private static void setActionTooltips(Component component)
	{
		if (component instanceof JButton)
		{
			JButton button = (JButton)component;
			if (button.getToolTipText() == null)
				button.setToolTipText(button.getText());
		}
		if (component instanceof Container)
			for (Component child : ((Container)component).getComponents())
				setActionTooltips(child);
	}
}
