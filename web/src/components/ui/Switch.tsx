import { FormControlLabel, Switch as MuiSwitch, type SwitchProps } from '@mui/material'

export type AppSwitchProps = SwitchProps & { label: string; hideLabel?: boolean }

/** Fixed geometry: 60×48 touch area, 44×24 track, 18×18 thumb and 20px travel. */
export function Switch({ label, hideLabel = false, sx, ...props }: AppSwitchProps) {
  return (
    <FormControlLabel
      label={label}
      sx={{
        '&&': {
          m: 0,
          minWidth: 0,
          minHeight: 48,
          display: 'inline-flex',
          flexDirection: 'row',
          alignItems: 'center',
          gap: hideLabel ? 0 : 1,
          flexShrink: hideLabel ? 0 : 1,
        },
        '& .MuiFormControlLabel-label': hideLabel
          ? {
              position: 'absolute',
              width: 1,
              height: 1,
              overflow: 'hidden',
              clipPath: 'inset(50%)',
              whiteSpace: 'nowrap',
            }
          : { minWidth: 0, fontSize: 16, lineHeight: '24px', overflowWrap: 'anywhere' },
      }}
      control={
        <MuiSwitch
          {...props}
          sx={[
            ...(Array.isArray(sx) ? sx : sx ? [sx] : []),
            {
              '&&': {
                boxSizing: 'border-box',
                width: 60,
                minWidth: 60,
                maxWidth: 60,
                height: 48,
                minHeight: 48,
                maxHeight: 48,
                flex: '0 0 60px',
                p: '12px 8px',
                overflow: 'visible',
              },
              '&& .MuiSwitch-track': {
                boxSizing: 'border-box',
                width: 44,
                height: 24,
                borderRadius: '12px',
                border: '1px solid',
                borderColor: 'divider',
                bgcolor: 'action.disabledBackground',
                opacity: 1,
              },
              '&& .MuiSwitch-switchBase': {
                boxSizing: 'border-box',
                width: 24,
                height: 24,
                p: '3px',
                m: 0,
                top: 12,
                left: 8,
                color: 'text.secondary',
                transform: 'translateX(0)',
              },
              '&& .MuiSwitch-thumb': {
                boxSizing: 'border-box',
                width: 18,
                minWidth: 18,
                maxWidth: 18,
                height: 18,
                minHeight: 18,
                maxHeight: 18,
                borderRadius: '50%',
                flexShrink: 0,
                boxShadow: '0 1px 2px #0003',
              },
              '&& .MuiSwitch-switchBase.Mui-checked': {
                transform: 'translateX(20px)',
                color: 'primary.contrastText',
              },
              '&& .MuiSwitch-switchBase.Mui-checked + .MuiSwitch-track': {
                bgcolor: 'primary.main',
                borderColor: 'primary.main',
                opacity: 1,
              },
              '&& .MuiSwitch-switchBase.Mui-disabled': { color: 'action.disabled' },
              '&& .MuiSwitch-switchBase.Mui-disabled + .MuiSwitch-track': {
                bgcolor: 'action.disabledBackground',
                borderColor: 'divider',
                opacity: 1,
              },
              '&& .MuiSwitch-input': {
                boxSizing: 'border-box',
                minHeight: 0,
                minWidth: 0,
                height: '100%',
                width: '300%',
                p: 0,
                m: 0,
                border: 0,
                borderRadius: 0,
              },
            },
          ]}
        />
      }
    />
  )
}
